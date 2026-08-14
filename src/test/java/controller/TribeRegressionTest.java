package controller;

import controller.tribe.TribeController;
import model.buildings.Dock;
import model.buildings.Outpost;
import model.buildings.TownHall;
import model.combat.CombatResolver;
import model.combat.CombatTargetType;
import model.combat.damage.MilitaryDamageChain;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.Road;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.mission.MissionStatus;
import model.tribe.relation.TribeRelationStatus;
import model.notification.NotificationType;
import model.units.Archer;
import model.units.Catapult;
import model.units.Swordsman;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TribeRegressionTest {
    @Test
    void newGameCreatesFiveDeterministicallyPlacedTribes() {
        GameState first = new GameInitializer().setupNewGame(5_005L);
        GameState second = new GameInitializer().setupNewGame(5_005L);

        assertEquals(TribeType.values().length, first.getTribes().size());
        assertEquals(TribeType.values().length,
                first.getTribes().stream().map(Tribe::getType).distinct().count());
        assertTrue(first.getTribes().stream().allMatch(tribe -> tribe.getCampHex().getBuilding() == tribe.getCamp()));
        assertTrue(first.getTribes().stream().allMatch(tribe -> HexUtils.distance(
                first.getGameMap(), first.getPlayerTownHall().getCurrentHex(), tribe.getCampHex()) >= 7));
        assertEquals(positions(first), positions(second));
    }

    @Test
    void relationshipStateTransitionsRequireExplicitAlliance() {
        TribeFixture fixture = fixture(TribeType.FARMER);
        Tribe tribe = fixture.tribe();

        tribe.changeRelation(-20);
        assertEquals(TribeRelationStatus.DISPLEASED, tribe.getRelationStatus());
        tribe.changeRelation(-30);
        assertEquals(TribeRelationStatus.ENEMY, tribe.getRelationStatus());
        assertTrue(tribe.establishPeace());
        tribe.changeRelation(80);
        assertEquals(70, tribe.getRelationScore());
        assertEquals(TribeRelationStatus.FRIENDLY, tribe.getRelationStatus());
        assertTrue(tribe.formAlliance());
        assertEquals(TribeRelationStatus.ALLIED, tribe.getRelationStatus());
        tribe.changeRelation(-1);
        assertEquals(TribeRelationStatus.FRIENDLY, tribe.getRelationStatus());
    }

    @Test
    void giftTransactionConsumesResourcesAndImprovesRelation() {
        TribeFixture fixture = fixture(TribeType.TRADER);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.FOOD, 50);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.STONE, 40);
        TribeController controller = new TribeController(fixture.state());

        assertTrue(controller.sendGift(fixture.tribe().getId(), ResourceType.FOOD, 50).successful());
        assertTrue(controller.sendGift(fixture.tribe().getId(), ResourceType.STONE, 40).successful());
        assertEquals(22, fixture.tribe().getRelationScore());
        assertEquals(TribeRelationStatus.FRIENDLY, fixture.tribe().getRelationStatus());
        assertEquals(0, fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(0, fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.STONE));
    }

    @Test
    void incompatibleAllianceCombinationIsRejected() {
        OwnerId playerId = OwnerId.create();
        Hex[] row = row(10);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 200, 10);
        assertTrue(townHall.placeOn(row[0]));
        Tribe farmer = new Tribe("Farmer", TribeType.FARMER, row[6]);
        Tribe mountain = new Tribe("Mountain", TribeType.MOUNTAIN, row[9]);
        farmer.discover();
        mountain.discover();
        farmer.changeRelation(70);
        mountain.changeRelation(70);
        GameState state = new GameState(map, playerId, new DeterministicRandom(51L), townHall,
                List.of(), List.of(farmer, mountain));
        TribeController controller = new TribeController(state);

        assertTrue(controller.requestAlliance(farmer.getId()).successful());
        assertFalse(controller.requestAlliance(mountain.getId()).successful());
        assertEquals(TribeRelationStatus.FRIENDLY, mountain.getRelationStatus());
    }

    @Test
    void deliveryMissionUsesFullStateLifecycleAndAtomicReward() {
        TribeFixture fixture = fixture(TribeType.FARMER);
        Tribe tribe = fixture.tribe();
        tribe.changeRelation(20);
        assertTrue(tribe.offerMission(1));
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 20);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.STONE, 10);
        TribeController controller = new TribeController(fixture.state());

        assertTrue(controller.acceptMission(tribe.getId()).successful());
        assertTrue(controller.fulfillMissionObjective(tribe.getId()).successful());
        assertEquals(MissionStatus.READY_TO_TURN_IN, tribe.getMission().orElseThrow().getStatus());
        assertTrue(controller.turnInMission(tribe.getId()).successful());
        assertEquals(MissionStatus.COMPLETED, tribe.getMission().orElseThrow().getStatus());
        assertEquals(35, tribe.getRelationScore());
        assertEquals(30, fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
    }

    @Test
    void missionDeadlineAppliesFailurePenaltyAndCooldown() {
        TribeFixture fixture = fixture(TribeType.FARMER);
        fixture.tribe().changeRelation(20);
        assertTrue(fixture.tribe().offerMission(1));
        assertTrue(new TribeController(fixture.state()).acceptMission(fixture.tribe().getId()).successful());

        for (int index = 0; index < 6; index++) new TurnController(fixture.state()).endTurn();

        assertEquals(MissionStatus.FAILED, fixture.tribe().getMission().orElseThrow().getStatus());
        assertEquals(10, fixture.tribe().getRelationScore());
        assertEquals(11, fixture.tribe().getMissionBlockedUntilTurn());
    }

    @Test
    void intrusionWarnsBeforeApplyingRelationPenalty() {
        TribeFixture fixture = fixture(TribeType.TRADER);
        Swordsman intruder = new Swordsman(fixture.state().getPlayerId(),
                fixture.state().getGameMap().getHex(0, 6));
        assertTrue(fixture.state().addUnit(intruder));

        new TurnController(fixture.state()).endTurn();
        assertEquals(0, fixture.tribe().getRelationScore());
        assertEquals(1, fixture.tribe().getMilitaryIntrusionTurns());
        new TurnController(fixture.state()).endTurn();
        assertEquals(-5, fixture.tribe().getRelationScore());
        assertEquals(2, fixture.tribe().getMilitaryIntrusionTurns());
    }

    @Test
    void militaryAidMissionConsumesCombatEventsAndGrantsUnits() {
        TribeFixture fixture = fixture(TribeType.WARRIOR);
        fixture.tribe().changeRelation(20);
        assertTrue(fixture.tribe().offerMission(1));
        TribeController controller = new TribeController(fixture.state());
        assertTrue(controller.acceptMission(fixture.tribe().getId()).successful());
        Hex attackerHex = fixture.state().getGameMap().getHex(0, 2);
        Hex defenderHex = fixture.state().getGameMap().getHex(0, 3);
        OwnerId enemyId = OwnerId.create();
        Swordsman attackerSwordsman = new Swordsman(fixture.state().getPlayerId(), attackerHex);
        Archer attackerArcher = new Archer(fixture.state().getPlayerId(), attackerHex);
        Swordsman defenderSwordsman = new Swordsman(enemyId, defenderHex);
        Archer defenderArcher = new Archer(enemyId, defenderHex);
        assertTrue(fixture.state().addUnit(attackerSwordsman));
        assertTrue(fixture.state().addUnit(attackerArcher));
        assertTrue(fixture.state().addUnit(defenderSwordsman));
        assertTrue(fixture.state().addUnit(defenderArcher));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 6, 1, 1));

        assertTrue(new CombatResolver(fixture.state(), dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(attackerHex, defenderHex).successful());
        assertEquals(MissionStatus.READY_TO_TURN_IN,
                fixture.tribe().getMission().orElseThrow().getStatus());
        assertTrue(controller.turnInMission(fixture.tribe().getId()).successful());
        assertEquals(5, fixture.state().getPlayerMilitaryUnits().size());
        assertEquals(40, fixture.tribe().getRelationScore());
    }

    @Test
    void roadAndDockMissionsDetectMapStateAtTurnEnd() {
        TribeFixture trader = fixture(TribeType.TRADER);
        trader.tribe().changeRelation(20);
        assertTrue(trader.tribe().offerMission(1));
        assertTrue(new TribeController(trader.state()).acceptMission(trader.tribe().getId()).successful());
        for (int column = 0; column <= 6; column++) {
            assertTrue(new Road(trader.state().getPlayerId())
                    .placeOn(trader.state().getGameMap().getHex(0, column)));
        }
        new TurnController(trader.state()).endTurn();
        assertEquals(MissionStatus.READY_TO_TURN_IN, trader.tribe().getMission().orElseThrow().getStatus());

        TribeFixture coastal = fixture(TribeType.COASTAL);
        coastal.tribe().changeRelation(20);
        assertTrue(coastal.tribe().offerMission(1));
        assertTrue(new TribeController(coastal.state()).acceptMission(coastal.tribe().getId()).successful());
        assertTrue(new Dock(coastal.state().getPlayerId())
                .placeOn(coastal.state().getGameMap().getHex(0, 4)));
        new TurnController(coastal.state()).endTurn();
        assertEquals(MissionStatus.READY_TO_TURN_IN, coastal.tribe().getMission().orElseThrow().getStatus());
    }

    @Test
    void enemyTribeRebuildsGuardianOnThirdTurn() {
        TribeFixture fixture = fixture(TribeType.FARMER);
        fixture.tribe().declareWar();

        new TurnController(fixture.state()).endTurn();
        new TurnController(fixture.state()).endTurn();
        assertTrue(fixture.state().getUnitsOwnedBy(fixture.tribe().getOwnerId()).isEmpty());
        new TurnController(fixture.state()).endTurn();

        assertEquals(1, fixture.state().getUnitsOwnedBy(fixture.tribe().getOwnerId()).size());
        assertEquals(3, fixture.tribe().getLastGuardianCreationTurn());
    }

    @Test
    void destroyedCampBecomesPlayerOutpostAndGrantsLoot() {
        TribeFixture fixture = fixture(TribeType.FARMER);
        Hex attackerHex = fixture.state().getGameMap().getHex(0, 6);
        Swordsman swordsman = new Swordsman(fixture.state().getPlayerId(), attackerHex);
        Catapult catapult = new Catapult(fixture.state().getPlayerId(), attackerHex);
        assertTrue(fixture.state().addUnit(swordsman));
        assertTrue(fixture.state().addUnit(catapult));
        CombatResolver resolver = new CombatResolver(fixture.state());

        assertTrue(resolver.attackStructure(attackerHex, fixture.tribe().getCampHex(), CombatTargetType.BUILDING)
                .successful());
        var result = resolver.attackStructure(attackerHex, fixture.tribe().getCampHex(), CombatTargetType.BUILDING);

        assertTrue(result.successful());
        assertTrue(result.structureDestroyed());
        assertTrue(fixture.tribe().isDefeated());
        assertInstanceOf(Outpost.class, fixture.tribe().getCampHex().getBuilding());
        assertTrue(fixture.state().isPlayerOwned(fixture.tribe().getCampHex().getBuilding()));
        assertEquals(25, fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
    }

    @Test
    void savePreservesTribeMissionStrategyAndCampReferences(@TempDir Path tempDirectory) {
        TribeFixture fixture = fixture(TribeType.TRADER);
        fixture.tribe().changeRelation(20);
        assertTrue(fixture.tribe().offerMission(1));
        assertTrue(new TribeController(fixture.state()).acceptMission(fixture.tribe().getId()).successful());
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("tribe-save.dat"));

        assertTrue(saveManager.save(fixture.state()));
        GameState loaded = saveManager.load().orElseThrow();
        Tribe loadedTribe = loaded.getTribes().get(0);

        assertEquals(fixture.tribe().getId(), loadedTribe.getId());
        assertEquals(20, loadedTribe.getRelationScore());
        assertEquals(MissionStatus.ACTIVE, loadedTribe.getMission().orElseThrow().getStatus());
        assertSame(loaded.getGameMap().getHex(0, 7), loadedTribe.getCampHex());
        assertSame(loadedTribe.getCamp(), loadedTribe.getCampHex().getBuilding());
        assertTrue(loadedTribe.getBehaviorStrategy() != null);
    }

    @Test
    void alliedTribesApplyPermanentEconomicAndCombatBenefits() {
        TribeFixture farmer = fixture(TribeType.FARMER);
        farmer.tribe().changeRelation(70);
        assertTrue(farmer.tribe().formAlliance());
        Hex farmHex = farmer.state().getGameMap().getHex(0, 1);
        model.buildings.Farm farm = new model.buildings.Farm(farmer.state().getPlayerId());
        assertTrue(farm.placeOn(farmHex));
        model.units.Worker worker = new model.units.Worker(farmer.state().getPlayerId(), farmHex);
        assertTrue(farmer.state().addUnit(worker));
        assertTrue(new controller.unit.WorkerController().stationWorker(worker, 1));
        farmer.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 10);

        new TurnController(farmer.state()).endTurn();
        assertEquals(4, farmer.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));

        TribeFixture warrior = fixture(TribeType.WARRIOR);
        warrior.tribe().changeRelation(70);
        assertTrue(warrior.tribe().formAlliance());
        Hex attackerHex = warrior.state().getGameMap().getHex(0, 4);
        Hex defenderHex = warrior.state().getGameMap().getHex(0, 5);
        Swordsman attacker = new Swordsman(warrior.state().getPlayerId(), attackerHex);
        Swordsman defender = new Swordsman(OwnerId.create(), defenderHex);
        assertTrue(warrior.state().addUnit(attacker));
        assertTrue(warrior.state().addUnit(defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(1, 1));

        var result = new CombatResolver(warrior.state(), dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(attackerHex, defenderHex);
        assertTrue(result.successful());
        assertEquals(1, result.attackerRolls().get(0).modifier());
        assertFalse(defender.isAlive());
    }

    @Test
    void warriorTribeUsesAggressiveStrategyDuringWar() {
        TribeFixture fixture = fixture(TribeType.WARRIOR);
        fixture.tribe().declareWar();
        Swordsman guardian = new Swordsman(fixture.tribe().getOwnerId(),
                fixture.state().getGameMap().getHex(0, 6));
        Swordsman player = new Swordsman(fixture.state().getPlayerId(),
                fixture.state().getGameMap().getHex(0, 5));
        assertTrue(fixture.state().addUnit(guardian));
        assertTrue(fixture.state().addUnit(player));

        new TurnController(fixture.state()).endTurn();

        assertTrue(fixture.state().getNotificationCenter().getNotificationsForTurn(1).stream()
                .anyMatch(notification -> notification.type() == NotificationType.TRIBE_ATTACK));
        assertEquals(1, guardian.getActionPoints());
    }

    private static TribeFixture fixture(TribeType type) {
        OwnerId playerId = OwnerId.create();
        Hex[] row = row(8);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 200, 10);
        assertTrue(townHall.placeOn(row[0]));
        Tribe tribe = new Tribe(type.getDisplayName(), type, row[7]);
        tribe.discover();
        return new TribeFixture(new GameState(map, playerId, new DeterministicRandom(50L), townHall,
                List.of(), List.of(tribe)), tribe);
    }

    private static Hex[] row(int width) {
        Hex[] row = new Hex[width];
        for (int index = 0; index < width; index++) {
            row[index] = new Hex(0, index, 500, TerrainType.PLAINS, null);
        }
        return row;
    }

    private static List<String> positions(GameState state) {
        return state.getTribes().stream()
                .map(tribe -> tribe.getType() + ":" + tribe.getCampHex().getRow() + ":" + tribe.getCampHex().getCol())
                .toList();
    }

    private record TribeFixture(GameState state, Tribe tribe) {
    }
}
