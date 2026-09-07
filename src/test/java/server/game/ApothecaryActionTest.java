package server.game;

import model.buildings.Apothecary;
import model.buildings.Farm;
import model.buildings.TownHallLevel;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.item.ConsumableItemType;
import model.map.Hex;
import model.map.TerrainType;
import model.production.ResearchTechnologyCommand;
import model.production.UnitProductionCommand;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.UnitType;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.identity.ConnectionIdentityRegistry;
import server.item.ServerApothecaryService;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.InMemoryMatchSaveStore;
import server.persistence.MatchSaveCodec;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class ApothecaryActionTest {
    @Test
    void constructionChargesResourcesApAndOneBuilderChargeAndPersistsIdentity() {
        Fixture fixture = new Fixture(true);
        Builder builder = fixture.builder(fixture.host);
        Hex target = builder.getCurrentHex();
        int ap = builder.getActionPoints();
        int charges = builder.getCharges();
        int wood = fixture.treasury(fixture.host).getAmount(ResourceType.WOOD);
        int stone = fixture.treasury(fixture.host).getAmount(ResourceType.STONE);
        fixture.activate();

        assertTrue(fixture.send(fixture.hostConnection, MatchActions.BUILD_APOTHECARY,
                Map.of("builderId", builder.getId().toString())).result().accepted());

        Apothecary building = assertInstanceOf(Apothecary.class, target.getBuilding());
        assertEquals(charges - 1, builder.getCharges());
        assertEquals(ap - 1, builder.getActionPoints());
        assertEquals(wood - 30, fixture.treasury(fixture.host).getAmount(ResourceType.WOOD));
        assertEquals(stone - 20, fixture.treasury(fixture.host).getAmount(ResourceType.STONE));
        assertEquals(2, fixture.match.revision());
        assertEquals(3, fixture.outbound.size());
        var restored = fixture.saved().gameMap().getHex(target.getRow(), target.getCol()).getBuilding();
        assertEquals(building.getId(), restored.getId());
        assertEquals(building.getCreatedAt(), restored.getCreatedAt());
    }

    @Test
    void constructionRejectsLevelTerrainForeignTerritoryAndMissingApWithoutMutation() {
        Fixture lowLevel = new Fixture(false);
        lowLevel.activate();
        lowLevel.assertBuildRejected("ACTION_NOT_PERMITTED");
        Fixture forest = new Fixture(true);
        forest.builder(forest.host).getCurrentHex().setTerrainType(TerrainType.FOREST);
        forest.activate();
        forest.assertBuildRejected("ACTION_NOT_PERMITTED");
        Fixture outside = new Fixture(true);
        Builder builder = outside.builder(outside.host);
        Hex target = outside.state.gameMap().getAllHexes().stream()
                .filter(hex -> !hex.hasUnits() && hex.getBuilding() == null)
                .filter(hex -> outside.state.territoryOwner(
                        new MapPosition(hex.getRow(), hex.getCol())).isEmpty()).findFirst().orElseThrow();
        target.setTerrainType(TerrainType.PLAINS);
        target.setInsideBorder(true);
        assertTrue(builder.relocateByHazard(target));
        outside.activate();
        outside.assertBuildRejected("ACTION_NOT_PERMITTED");
        Fixture noAp = new Fixture(true);
        noAp.builder(noAp.host).decreaseActionPoints(100);
        noAp.activate();
        noAp.assertBuildRejected("INSUFFICIENT_ACTION_POINTS");
    }

    @Test
    void cannotBuildUsingAnotherPlayersBuilderOrOverwriteAnExistingStructure() {
        Fixture fixture = new Fixture(true);
        Builder ownBuilder = fixture.builder(fixture.host);
        fixture.activate();
        assertFalse(fixture.send(fixture.hostConnection, MatchActions.BUILD_APOTHECARY,
                Map.of("builderId", fixture.builder(fixture.guest).getId().toString())).result().accepted());
        assertEquals("NOT_OWNER", fixture.errorCode());
        fixture.outbound.clear();
        assertTrue(new Farm(fixture.host).placeOn(ownBuilder.getCurrentHex()));
        fixture.outbound.clear();
        assertFalse(fixture.send(fixture.hostConnection, MatchActions.BUILD_APOTHECARY,
                Map.of("builderId", ownBuilder.getId().toString())).result().accepted());
        assertEquals("ACTION_NOT_PERMITTED", fixture.errorCode());
    }

    @Test
    void finalConstructionChargeRemovesTheBuilderAndKeepsItsBuilding() {
        Fixture fixture = new Fixture(true);
        Builder builder = fixture.builder(fixture.host);
        builder.build(1);
        builder.build(1);
        Hex target = builder.getCurrentHex();
        fixture.activate();

        assertTrue(fixture.send(fixture.hostConnection, MatchActions.BUILD_APOTHECARY,
                Map.of("builderId", builder.getId().toString())).result().accepted());

        assertFalse(builder.isAlive());
        assertTrue(fixture.state.findUnit(builder.getId().toString()).isEmpty());
        assertInstanceOf(Apothecary.class, target.getBuilding());
    }

    @Test
    void multipleApothecariesFinishAlongsideTownProductionOnlyOnTheirOwnersEndTurn() {
        Fixture fixture = new Fixture(true);
        Apothecary first = fixture.build(fixture.host);
        Apothecary second = fixture.build(fixture.host);
        Apothecary guestBuilding = fixture.placeForGuest();
        var town = fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall();
        var game = fixture.state.requirePlayer(fixture.host).gameState();
        assertTrue(town.getProductionQueue().submit(new UnitProductionCommand(UnitType.WORKER), game));
        assertTrue(town.getProductionQueue().submit(
                new ResearchTechnologyCommand(TechnologyType.STONE_MINE_TECH), game));
        assertTrue(guestBuilding.queueItem(ConsumableItemType.MOVEMENT,
                fixture.treasury(fixture.guest), MatchTestFactory.NOW));
        fixture.activate();
        fixture.queue(first, "TELEPORT");
        fixture.queue(second, "COMBAT");
        assertEquals(0, fixture.state.requirePlayer(fixture.host).itemInventory().items().size());

        assertTrue(fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of()).result().accepted());

        var inventory = fixture.state.requirePlayer(fixture.host).itemInventory();
        assertEquals(1, inventory.count(ConsumableItemType.TELEPORT));
        assertEquals(1, inventory.count(ConsumableItemType.COMBAT));
        assertTrue(first.getProductionQueue().canAcceptOrder());
        assertTrue(second.getProductionQueue().canAcceptOrder());
        assertEquals(1, town.getProductionQueue().getActiveProductionCommand().orElseThrow().getTurnsRemaining());
        assertEquals(2, town.getProductionQueue().getActiveResearchCommand().orElseThrow().getTurnsRemaining());
        assertTrue(fixture.state.requirePlayer(fixture.guest).itemInventory().items().isEmpty());
        assertEquals(1, guestBuilding.getProductionQueue().activeOrder().orElseThrow().getTurnsRemaining());
        assertTrue(fixture.send(fixture.guestConnection, MatchActions.END_TURN, Map.of()).result().accepted());
        assertEquals(2, inventory.items().size());
        assertEquals(1, fixture.state.requirePlayer(fixture.guest).itemInventory().items().size());
    }

    @Test
    void pendingSaveResumesWithoutExtraProgressAndFinishedItemsKeepTheirIdentity() {
        Fixture fixture = new Fixture(true);
        Apothecary building = fixture.build(fixture.host);
        fixture.activate();
        fixture.queue(building, "MOVEMENT");
        var saved = fixture.saves.load(fixture.match.id()).orElseThrow();
        AuthoritativeMatchState pending = new MatchSaveCodec().decode(saved);
        Apothecary restoredBuilding = (Apothecary) pending.gameMap()
                .getHex(building.getCurrentHex().getRow(), building.getCurrentHex().getCol()).getBuilding();
        assertEquals(building.getProductionQueue().activeOrder().orElseThrow().getId(),
                restoredBuilding.getProductionQueue().activeOrder().orElseThrow().getId());
        assertEquals(1, restoredBuilding.getProductionQueue().activeOrder().orElseThrow().getTurnsRemaining());
        assertTrue(pending.requirePlayer(fixture.host).itemInventory().items().isEmpty());
        OnlineMatch restored = OnlineMatch.restore(saved, fixture.identities,
                sent -> DispatchReport.complete(sent.size()), fixture.saves);
        assertTrue(restored.handle(fixture.hostConnection,
                fixture.messages.actionRequest(new ActionRequest(MatchActions.END_TURN, Map.of())))
                .result().accepted());
        var item = restored.snapshotCopy().value().requirePlayer(fixture.host).itemInventory().items().get(0);
        var roundTrip = restored.snapshotCopy().value().requirePlayer(fixture.host).itemInventory().items();
        assertEquals(1, roundTrip.size());
        assertEquals(item.getId(), roundTrip.get(0).getId());
        assertEquals(item.getCreatedAt(), roundTrip.get(0).getCreatedAt());
    }

    @Test
    void malformedEnemyBusyInactiveAndReservedResourceOrdersAreRejected() {
        Fixture fixture = new Fixture(true);
        Apothecary own = fixture.build(fixture.host);
        Apothecary foreign = fixture.placeForGuest();
        fixture.activate();
        fixture.assertQueueRejected(fixture.hostConnection, own, "NOT_AN_ITEM", "INVALID_ARGUMENT");
        fixture.assertQueueRejected(fixture.hostConnection, foreign, "MOVEMENT", "NOT_OWNER");
        fixture.assertQueueRejected(fixture.guestConnection, foreign, "MOVEMENT", "NOT_ACTIVE_PLAYER");
        int availableWood = fixture.treasury(fixture.host).getAmount(ResourceType.WOOD);
        assertTrue(fixture.treasury(fixture.host).reserve(Map.of(ResourceType.WOOD, availableWood)));
        fixture.assertQueueRejected(fixture.hostConnection, own, "MOVEMENT", "INSUFFICIENT_RESOURCES");
        assertTrue(fixture.treasury(fixture.host).releaseReservation(Map.of(ResourceType.WOOD, availableWood)));
        fixture.queue(own, "MOVEMENT");
        fixture.assertQueueRejected(fixture.hostConnection, own, "COMBAT", "ACTION_NOT_PERMITTED");
    }

    @Test
    void duplicateConcurrentOrdersConsumeResourcesOnce() throws Exception {
        Fixture fixture = new Fixture(true);
        Apothecary building = fixture.build(fixture.host);
        fixture.activate();
        int wood = fixture.treasury(fixture.host).getAmount(ResourceType.WOOD);
        int food = fixture.treasury(fixture.host).getAmount(ResourceType.FOOD);
        var executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> submit = () -> fixture.send(fixture.hostConnection, MatchActions.QUEUE_ITEM,
                    Map.of("buildingId", building.getId().toString(), "itemType", "MOVEMENT"))
                    .result().accepted();
            var results = executor.invokeAll(List.of(submit, submit));
            assertEquals(1, results.stream().filter(future -> {
                try { return future.get(); } catch (Exception failure) { throw new AssertionError(failure); }
            }).count());
            assertEquals(wood - 10, fixture.treasury(fixture.host).getAmount(ResourceType.WOOD));
            assertEquals(food - 15, fixture.treasury(fixture.host).getAmount(ResourceType.FOOD));
            assertEquals(2, fixture.match.revision());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void disabledApothecaryPausesAndDestroyedApothecaryNeverProduces() {
        Fixture fixture = new Fixture(true);
        Apothecary paused = fixture.build(fixture.host);
        Apothecary destroyed = fixture.build(fixture.host);
        fixture.activate();
        fixture.queue(paused, "MOVEMENT");
        fixture.queue(destroyed, "COMBAT");
        paused.disableThroughTurn(1);
        destroyed.destroy();
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        assertTrue(fixture.state.requirePlayer(fixture.host).itemInventory().items().isEmpty());
        assertEquals(1, paused.getProductionQueue().activeOrder().orElseThrow().getTurnsRemaining());
        fixture.send(fixture.guestConnection, MatchActions.END_TURN, Map.of());
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        assertEquals(1, fixture.state.requirePlayer(fixture.host).itemInventory().count(ConsumableItemType.MOVEMENT));
        assertEquals(0, fixture.state.requirePlayer(fixture.host).itemInventory().count(ConsumableItemType.COMBAT));
    }

    @Test
    void townHallTemporaryDisableDoesNotCoupleItsQueueToApothecary() {
        Fixture fixture = new Fixture(true);
        Apothecary building = fixture.build(fixture.host);
        fixture.state.requirePlayer(fixture.host).gameState().getPlayerTownHall().disableThroughTurn(5);
        fixture.activate();
        fixture.queue(building, "MOVEMENT");
        fixture.send(fixture.hostConnection, MatchActions.END_TURN, Map.of());
        assertEquals(1, fixture.state.requirePlayer(fixture.host).itemInventory().count(ConsumableItemType.MOVEMENT));
    }

    private static final class Fixture {
        private final AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        private final OwnerId host = state.players().get(0).playerId();
        private final OwnerId guest = state.players().get(1).playerId();
        private final ConnectionId hostConnection = ConnectionId.create();
        private final ConnectionId guestConnection = ConnectionId.create();
        private final ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        private final CopyOnWriteArrayList<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        private final InMemoryMatchSaveStore saves = new InMemoryMatchSaveStore();
        private final MessageFactory messages = new MessageFactory();
        private final OnlineMatch match;

        Fixture(boolean upgraded) {
            for (MatchPlayer player : state.players()) {
                if (upgraded) assertTrue(player.gameState().getPlayerTownHall().upgradeTo(TownHallLevel.SETTLEMENT));
                for (ResourceType resource : List.of(ResourceType.FOOD, ResourceType.WOOD,
                        ResourceType.STONE, ResourceType.IRON)) treasury(player.playerId()).addResource(resource, 150);
                player.gameState().getPlayerUnits().stream().filter(Builder.class::isInstance)
                        .forEach(unit -> unit.getCurrentHex().setTerrainType(TerrainType.PLAINS));
            }
            identities.authenticate(hostConnection, host);
            identities.authenticate(guestConnection, guest);
            match = new OnlineMatch(state, identities, sent -> {
                outbound.addAll(sent);
                return DispatchReport.complete(sent.size());
            }, saves, Clock.fixed(MatchTestFactory.NOW, ZoneOffset.UTC));
        }

        Builder builder(OwnerId playerId) {
            return state.requirePlayer(playerId).gameState().getPlayerUnits().stream()
                    .filter(Builder.class::isInstance).map(Builder.class::cast)
                    .filter(unit -> unit.getCurrentHex().getBuilding() == null).findFirst().orElseGet(() ->
                            state.requirePlayer(playerId).gameState().getPlayerUnits().stream()
                                    .filter(Builder.class::isInstance).map(Builder.class::cast).findFirst().orElseThrow());
        }

        Apothecary build(OwnerId playerId) {
            return new ServerApothecaryService().construct(state, playerId, builder(playerId).getId().toString());
        }

        Apothecary placeForGuest() {
            Apothecary building = new Apothecary(guest);
            assertTrue(building.placeOn(builder(guest).getCurrentHex()));
            return building;
        }

        model.resources.Treasury treasury(OwnerId playerId) {
            return state.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
        }

        void activate() {
            assertTrue(match.activate().successful());
            outbound.clear();
        }

        server.concurrent.CommandExecution<server.action.ActionDecision> send(
                ConnectionId connection, String action, Map<String, String> arguments
        ) {
            return match.handle(connection, messages.actionRequest(new ActionRequest(action, arguments)));
        }

        void queue(Apothecary building, String type) {
            outbound.clear();
            assertTrue(send(hostConnection, MatchActions.QUEUE_ITEM,
                    Map.of("buildingId", building.getId().toString(), "itemType", type)).result().accepted());
        }

        void assertBuildRejected(String code) {
            Builder builder = builder(host);
            int wood = treasury(host).getAmount(ResourceType.WOOD);
            int charge = builder.getCharges();
            long revision = match.revision();
            outbound.clear();
            assertFalse(send(hostConnection, MatchActions.BUILD_APOTHECARY,
                    Map.of("builderId", builder.getId().toString())).result().accepted());
            assertEquals(code, errorCode());
            assertEquals(revision, match.revision());
            assertEquals(wood, treasury(host).getAmount(ResourceType.WOOD));
            assertEquals(charge, builder.getCharges());
        }

        void assertQueueRejected(ConnectionId connection, Apothecary building, String type, String code) {
            long revision = match.revision();
            int wood = treasury(host).getAmount(ResourceType.WOOD);
            outbound.clear();
            assertFalse(send(connection, MatchActions.QUEUE_ITEM,
                    Map.of("buildingId", building.getId().toString(), "itemType", type)).result().accepted());
            assertEquals(code, errorCode());
            assertEquals(revision, match.revision());
            assertEquals(wood, treasury(host).getAmount(ResourceType.WOOD));
        }

        String errorCode() {
            return ((ErrorResponse) outbound.get(0).message().payload()).code();
        }

        AuthoritativeMatchState saved() {
            return new MatchSaveCodec().decode(saves.load(match.id()).orElseThrow());
        }
    }
}
