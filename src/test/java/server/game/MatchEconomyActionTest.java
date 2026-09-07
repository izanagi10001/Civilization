package server.game;

import model.buildings.BuildingType;
import model.buildings.Farm;
import model.buildings.TownHallLevel;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.Unit;
import model.units.Worker;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import server.action.ActionDecision;
import server.concurrent.CommandExecution;
import server.concurrent.DispatchReport;
import server.economy.EconomyStateProjector;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;
import server.persistence.MatchSaveCodec;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchEconomyActionTest {
    @Test
    void farmConstructionUsesAuthoritativeTerritoryAndPersistsCostActionPointAndCharge() {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        Hex target = builder.getCurrentHex();
        fixture.farmland(target);
        target.setInsideBorder(false);
        int actionPoints = builder.getActionPoints();
        fixture.activate();

        assertTrue(fixture.build(builder, BuildingType.FARM).result().accepted());

        AuthoritativeMatchState saved = fixture.saved();
        Hex built = saved.gameMap().getHex(target.getRow(), target.getCol());
        assertTrue(built.getBuilding() instanceof Farm);
        assertTrue(built.getBuilding().isOwnedBy(fixture.host));
        assertNotNull(built.getBuilding().getCreatedAt());
        Builder savedBuilder = (Builder) saved.findUnit(builder.getId().toString()).orElseThrow();
        assertEquals(actionPoints - 1, savedBuilder.getActionPoints());
        assertEquals(2, savedBuilder.getCharges());
        assertEquals(40, fixture.wood(saved));
        assertEquals(2, saved.revision());
        assertFalse(built.isInsideBorder());
    }

    @Test
    void forgedGlobalBorderCannotAuthorizeBuildingInAnotherPlayersTerritory() {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        Hex foreign = fixture.state.territoryOwners().entrySet().stream()
                .filter(entry -> entry.getValue().equals(fixture.guest))
                .map(entry -> fixture.state.gameMap().getHex(entry.getKey().row(), entry.getKey().column()))
                .filter(hex -> hex.getBuilding() == null).findFirst().orElseThrow();
        for (Unit occupant : List.copyOf(foreign.getUnits())) fixture.state.requirePlayer(fixture.guest)
                .gameState().removeUnit(occupant);
        assertTrue(builder.relocateByHazard(foreign));
        fixture.farmland(foreign);
        foreign.setInsideBorder(true);
        fixture.activate();

        fixture.assertRejected(fixture.build(builder, BuildingType.FARM), "NOT_OWNER");

        assertNull(foreign.getBuilding());
        assertEquals(50, fixture.wood(fixture.state));
        assertEquals(3, builder.getCharges());
        assertEquals(1, fixture.match.revision());
    }

    @Test
    void rejectsForeignBuildersWrongUnitKindsMissingTechnologyAndUnaffordableCosts() {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        Hex target = builder.getCurrentHex();
        target.setTerrainType(TerrainType.MOUNTAIN);
        target.setResourceType(ResourceType.STONE);
        fixture.activate();

        fixture.assertRejected(fixture.build(fixture.builder(fixture.guest), BuildingType.FARM), "NOT_OWNER");
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.BUILD_BUILDING,
                Map.of("builderId", fixture.worker().getId().toString(), "buildingType", "FARM")), "INVALID_ARGUMENT");
        fixture.assertRejected(fixture.build(builder, BuildingType.STONE_MINE), "ACTION_NOT_PERMITTED");
        fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall().getTechnologyManager()
                .unlockTechnology(TechnologyType.STONE_MINE_TECH);
        fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall().getTreasury()
                .consumeResource(ResourceType.WOOD, 50);
        fixture.assertRejected(fixture.build(builder, BuildingType.STONE_MINE), "INSUFFICIENT_RESOURCES");
        assertEquals(1, fixture.match.revision());
        assertEquals(3, builder.getCharges());
        assertNull(target.getBuilding());
    }

    @Test
    void builderNeedsActionPointsAndCanonicalMapMembership() {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        Hex target = builder.getCurrentHex();
        fixture.farmland(target);
        builder.decreaseActionPoints(builder.getActionPoints());
        fixture.activate();

        fixture.assertRejected(fixture.build(builder, BuildingType.FARM), "INSUFFICIENT_ACTION_POINTS");
        builder.resetActionPoints();
        Hex impostor = new Hex(target.getRow(), target.getCol(), 100, TerrainType.GRASSLAND, ResourceType.FOOD);
        assertTrue(builder.relocateByHazard(impostor));
        fixture.assertRejected(fixture.build(builder, BuildingType.FARM), "ACTION_NOT_PERMITTED");

        assertEquals(50, fixture.wood(fixture.state));
        assertEquals(3, builder.getCharges());
        assertNull(impostor.getBuilding());
        assertNull(target.getBuilding());
    }

    @Test
    void thirdConstructionConsumesBuilderWithoutLeavingAGhostOnTheHexOrInTheSave() {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        List<Hex> targets = fixture.state.territoryOwners().entrySet().stream()
                .filter(entry -> entry.getValue().equals(fixture.host))
                .map(entry -> fixture.state.gameMap().getHex(entry.getKey().row(), entry.getKey().column()))
                .filter(hex -> hex.getBuilding() == null).limit(3).toList();
        fixture.activate();
        for (Hex target : targets) {
            if (builder.getCurrentHex() != target) assertTrue(builder.relocateByHazard(target));
            fixture.farmland(target);
            assertTrue(fixture.build(builder, BuildingType.FARM).result().accepted());
        }

        assertEquals(0, builder.getCharges());
        assertFalse(builder.isAlive());
        assertTrue(fixture.state.findUnit(builder.getId().toString()).isEmpty());
        assertTrue(targets.stream().noneMatch(hex -> hex.containsUnit(builder)));
        assertTrue(fixture.saved().findUnit(builder.getId().toString()).isEmpty());
        assertEquals(20, fixture.wood(fixture.saved()));
    }

    @Test
    void stationingWorkerConsumesOneActionPointAndProducesFoodOnOwnersTurn() {
        Fixture fixture = new Fixture();
        Worker worker = fixture.worker();
        Hex target = worker.getCurrentHex();
        fixture.farmland(target);
        Farm farm = new Farm(fixture.host);
        assertTrue(farm.placeOn(target));
        int points = worker.getActionPoints();
        fixture.activate();
        Map<String, String> arguments = Map.of("workerId", worker.getId().toString(), "buildingId", farm.getId().toString());

        assertTrue(fixture.send(fixture.hostConnection, MatchActions.STATION_WORKER, arguments).result().accepted());
        assertEquals(points - 1, worker.getActionPoints());
        assertTrue(worker.isWorking());
        assertEquals(List.of(worker), farm.getStationedWorkers());
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.STATION_WORKER, arguments),
                "ACTION_NOT_PERMITTED");
        fixture.nextRound();

        assertTrue(farm.getLastTurnYield() > 0);
        Worker saved = (Worker) fixture.saved().findUnit(worker.getId().toString()).orElseThrow();
        assertTrue(saved.isWorking());
        assertEquals(farm.getId(), saved.getWorkplace().getId());
    }

    @Test
    void stationingRejectsRemoteAndForeignBuildingsWithoutSpendingActionPoints() {
        Fixture fixture = new Fixture();
        Worker worker = fixture.worker();
        Farm foreign = new Farm(fixture.guest);
        assertTrue(foreign.placeOn(worker.getCurrentHex()));
        fixture.activate();
        int points = worker.getActionPoints();
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.STATION_WORKER,
                Map.of("workerId", worker.getId().toString(), "buildingId", foreign.getId().toString())), "NOT_OWNER");
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.STATION_WORKER,
                Map.of("workerId", worker.getId().toString(), "buildingId", fixture.state.requirePlayer(fixture.host)
                        .gameState().getPlayerTownHall().getId().toString())), "ACTION_NOT_PERMITTED");
        assertEquals(points, worker.getActionPoints());
        assertFalse(worker.isWorking());
        assertEquals(1, fixture.match.revision());
    }

    @Test
    void unitAndResearchQueuesRunInParallelAndRejectDuplicateLaneSpending() {
        Fixture fixture = new Fixture();
        fixture.activate();
        assertTrue(fixture.send(fixture.hostConnection, MatchActions.QUEUE_UNIT,
                Map.of("unitType", "WORKER")).result().accepted());
        assertTrue(fixture.send(fixture.hostConnection, MatchActions.QUEUE_TECHNOLOGY,
                Map.of("technologyType", "STONE_MINE_TECH")).result().accepted());
        assertEquals(2, fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall()
                .getProductionQueue().getActiveCommands().size());
        int availableWood = fixture.wood(fixture.state);
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.QUEUE_UNIT,
                Map.of("unitType", "BUILDER")), "ACTION_NOT_PERMITTED");
        assertEquals(availableWood, fixture.wood(fixture.state));
        for (int turn = 0; turn < 3; turn++) fixture.nextRound();

        var saved = fixture.saved().requirePlayer(fixture.host).gameState();
        assertTrue(saved.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.STONE_MINE_TECH));
        assertEquals(3, saved.getPlayerUnits().stream().filter(Worker.class::isInstance).count());
        assertTrue(saved.getPlayerTownHall().getProductionQueue().getActiveCommands().isEmpty());
    }

    @Test
    void townHallUpgradeCompletesAtLevelTwoAfterThreeOwnTurnsAndConsumesCostOnce() {
        Fixture fixture = new Fixture();
        var townHall = fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall();
        townHall.getTreasury().addResource(ResourceType.STONE, 30);
        fixture.activate();
        assertTrue(fixture.send(fixture.hostConnection, MatchActions.QUEUE_TOWN_HALL_UPGRADE, Map.of())
                .result().accepted());
        assertEquals(0, townHall.getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(0, townHall.getTreasury().getAmount(ResourceType.STONE));
        for (int turn = 0; turn < 3; turn++) fixture.nextRound();

        assertEquals(TownHallLevel.SETTLEMENT,
                fixture.saved().requirePlayer(fixture.host).gameState().getPlayerTownHall().getLevel());
        assertEquals(9, fixture.wood(fixture.saved()));
    }

    @Test
    void productionRejectsWrongTurnsBadArgumentsLockedUnitsAndDisabledTownHall() {
        Fixture fixture = new Fixture();
        fixture.activate();
        fixture.assertRejected(fixture.send(fixture.guestConnection, MatchActions.QUEUE_UNIT,
                Map.of("unitType", "WORKER")), "NOT_ACTIVE_PLAYER");
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.QUEUE_UNIT,
                Map.of("unitType", "INVALID")), "INVALID_ARGUMENT");
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.QUEUE_UNIT,
                Map.of("unitType", "CAVALRY")), "ACTION_NOT_PERMITTED");
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.QUEUE_TECHNOLOGY,
                Map.of("technologyType", "IRON_MINE_TECH")), "ACTION_NOT_PERMITTED");
        fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall().disableThroughTurn(5);
        fixture.assertRejected(fixture.send(fixture.hostConnection, MatchActions.QUEUE_UNIT,
                Map.of("unitType", "WORKER")), "ACTION_NOT_PERMITTED");
        assertEquals(50, fixture.wood(fixture.state));
        assertEquals(1, fixture.match.revision());
    }

    @Test
    void concurrentConstructionCannotSpendTwiceOrUseAnExtraCharge() throws Exception {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        fixture.farmland(builder.getCurrentHex());
        fixture.activate();
        var executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<CommandExecution<ActionDecision>>> commands = List.of(
                    () -> fixture.build(builder, BuildingType.FARM), () -> fixture.build(builder, BuildingType.FARM));
            var results = executor.invokeAll(commands);
            int accepted = 0;
            for (var result : results) if (result.get().result().accepted()) accepted++;
            assertEquals(1, accepted);
            assertEquals(40, fixture.wood(fixture.saved()));
            assertEquals(2, builder.getCharges());
            assertEquals(2, fixture.match.revision());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void economyProjectionIncludesOnlyLocalSubjectsAndUsesAuthoritativeAvailability() {
        Fixture fixture = new Fixture();
        Builder builder = fixture.builder(fixture.host);
        fixture.farmland(builder.getCurrentHex());
        Map<String, String> fields = new HashMap<>();
        EconomyStateProjector projector = new EconomyStateProjector();
        projector.project(fields, fixture.state, fixture.state.requirePlayer(fixture.host));
        String subjectKey = fields.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".subjectId") && entry.getValue().equals(builder.getId().toString()))
                .filter(entry -> fields.get(entry.getKey().replace("subjectId", "target")).equals("FARM"))
                .findFirst().orElseThrow().getKey();
        assertEquals("true", fields.get(subjectKey.replace("subjectId", "enabled")));
        assertTrue(fixture.state.requirePlayer(fixture.guest).gameState().getPlayerUnits().stream()
                .noneMatch(unit -> fields.containsValue(unit.getId().toString())));
        fixture.state.endTurn(fixture.host);
        projector.project(fields, fixture.state, fixture.state.requirePlayer(fixture.host));
        assertEquals("false", fields.get(subjectKey.replace("subjectId", "enabled")));
        assertEquals("Wait for your turn.", fields.get(subjectKey.replace("subjectId", "reason")));
    }

    private static final class Fixture {
        private final AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        private final OwnerId host = state.players().get(0).playerId();
        private final OwnerId guest = state.players().get(1).playerId();
        private final ConnectionId hostConnection = ConnectionId.create();
        private final ConnectionId guestConnection = ConnectionId.create();
        private final CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        private final InMemoryMatchSaveStore saves = new InMemoryMatchSaveStore();
        private final MessageFactory messages = new MessageFactory();
        private final OnlineMatch match;

        private Fixture() {
            ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
            identities.authenticate(hostConnection, host);
            identities.authenticate(guestConnection, guest);
            match = new OnlineMatch(state, identities, sent -> {
                outbound.addAll(sent);
                return DispatchReport.complete(sent.size());
            }, saves);
        }

        private void activate() {
            assertTrue(match.activate().successful());
            outbound.clear();
        }

        private Builder builder(OwnerId owner) {
            return state.requirePlayer(owner).gameState().getPlayerUnits().stream()
                    .filter(Builder.class::isInstance).map(Builder.class::cast).findFirst().orElseThrow();
        }

        private Worker worker() {
            return state.requirePlayer(host).gameState().getPlayerUnits().stream()
                    .filter(Worker.class::isInstance).map(Worker.class::cast).findFirst().orElseThrow();
        }

        private void farmland(Hex hex) {
            hex.setTerrainType(TerrainType.GRASSLAND);
            hex.setResourceType(ResourceType.FOOD);
            hex.setResourceCapacity(100);
        }

        private CommandExecution<ActionDecision> build(Builder builder, BuildingType type) {
            return send(hostConnection, MatchActions.BUILD_BUILDING,
                    Map.of("builderId", builder.getId().toString(), "buildingType", type.name()));
        }

        private CommandExecution<ActionDecision> send(ConnectionId connection, String action, Map<String, String> args) {
            return match.handle(connection, messages.actionRequest(new ActionRequest(action, args)));
        }

        private void assertRejected(CommandExecution<ActionDecision> execution, String code) {
            assertFalse(execution.result().accepted());
            assertFalse(execution.stateChanged());
            assertEquals(code, ((ErrorResponse) outbound.get(outbound.size() - 1).message().payload()).code());
        }

        private void nextRound() {
            assertTrue(send(hostConnection, MatchActions.END_TURN, Map.of()).result().accepted());
            assertTrue(send(guestConnection, MatchActions.END_TURN, Map.of()).result().accepted());
        }

        private int wood(AuthoritativeMatchState state) {
            return state.requirePlayer(host).gameState().getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD);
        }

        private AuthoritativeMatchState saved() {
            return new MatchSaveCodec().decode(saves.load(match.id()).orElseThrow());
        }
    }
}
