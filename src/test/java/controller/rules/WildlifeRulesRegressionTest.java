package controller.rules;

import model.buildings.Farm;
import model.combat.CombatResolver;
import model.combat.damage.MilitaryDamageChain;
import model.disaster.BearBehaviorService;
import model.disaster.BearAttackDisaster;
import model.disaster.EarthquakeDisaster;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.TerrainType;
import model.map.Wall;
import model.notification.NotificationType;
import model.units.*;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.List;

import static controller.rules.RulesFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class WildlifeRulesRegressionTest {
    @Test
    void swordsmanKeepsAssignmentApRangeAndOneCombatHitWithoutOnePhysicalHp() {
        Swordsman sword = new Swordsman(OwnerId.create(), null);
        assertEquals(2, sword.getMaxActionPoints());
        assertEquals(1, sword.getKind().getAttackRange());
        assertEquals(10, sword.getKind().getStructureDamage());
        assertEquals(1, sword.getRemainingCombatHits());
        assertEquals(100, sword.getHitPoints());
        assertEquals(20, sword.applyDamage(20));
        assertTrue(sword.isAlive());
        assertEquals(1, sword.getRemainingCombatHits());
        sword.applyCombatHit();
        assertFalse(sword.isAlive());
    }

    @Test
    void cavalryRetainsTwoBattleHitsAndEnvironmentalWounds() {
        Cavalry cavalry = new Cavalry(OwnerId.create(), null);
        cavalry.applyDamage(35);
        assertEquals(65, cavalry.getHitPoints());
        assertEquals(2, cavalry.getRemainingCombatHits());
        cavalry.applyCombatHit();
        assertEquals(15, cavalry.getHitPoints());
        assertEquals(1, cavalry.getRemainingCombatHits());
        cavalry.applyCombatHit();
        assertFalse(cavalry.isAlive());
    }

    @Test
    void catapultKeepsItsExistingFiftyHpDurability() {
        Catapult catapult = new Catapult(OwnerId.create(), null);
        assertEquals(50, catapult.getHitPoints());
        catapult.applyCombatHit();
        assertEquals(49, catapult.getHitPoints());
        catapult.applyDamage(20);
        assertEquals(29, catapult.getHitPoints());
    }

    @Test
    void earthquakeDoesNotInstantlyKillAHealthySwordsman() {
        GameState state = game();
        Swordsman sword = new Swordsman(state.getPlayerId(), hex(state, 1));
        assertTrue(state.addUnit(sword));
        new EarthquakeDisaster().triggerAt(state, 1, hex(state, 0));
        assertEquals(90, sword.getHitPoints());
        assertEquals(1, sword.getRemainingCombatHits());
    }

    @Test
    void bearAttacksCivilianOnlyOncePerTurnIncludingAfterSaveLoad() throws Exception {
        GameState state = game();
        Worker worker = new Worker(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(worker));
        Bear bear = addBear(state);
        BearBehaviorService service = new BearBehaviorService();
        service.process(state);
        assertEquals(65, worker.getHitPoints());
        assertEquals(0, bear.getActionPoints());
        service.process(state);
        assertEquals(65, worker.getHitPoints());
        GameState loaded = roundTrip(state);
        service.process(loaded);
        Worker loadedWorker = (Worker) loaded.findUnit(worker.getId()).orElseThrow();
        assertEquals(65, loadedWorker.getHitPoints());
        loaded.advanceTurn();
        service.process(loaded);
        assertEquals(30, loadedWorker.getHitPoints());
        loaded.advanceTurn();
        service.process(loaded);
        assertFalse(loadedWorker.isAlive());
        assertFalse(hex(loaded, 2).containsUnit(loadedWorker));
        assertTrue(loaded.findUnit(worker.getId()).isEmpty());
    }

    @Test
    void aWinningOrTiedDefenseUsesTwoDiceAndProtectsCivilian() {
        for (List<Integer> rolls : List.of(List.of(5, 1, 6), List.of(6, 1, 6))) {
            GameState state = game();
            Worker worker = new Worker(state.getPlayerId(), hex(state, 2));
            Swordsman guard = new Swordsman(state.getPlayerId(), hex(state, 2));
            assertTrue(state.addUnit(worker));
            assertTrue(state.addUnit(guard));
            Bear bear = addBear(state);
            ArrayDeque<Integer> dice = new ArrayDeque<>(rolls);
            new BearBehaviorService().process(state, dice::removeFirst);
            assertTrue(dice.isEmpty());
            assertFalse(bear.isAlive());
            assertFalse(state.getActiveUnits().contains(bear));
            assertEquals(100, worker.getHitPoints());
            assertEquals(100, guard.getHitPoints());
            assertEquals(1, guard.getActionPoints());
            String message = state.getNotificationCenter().getNotifications().get(0).message();
            assertTrue(message.contains("defender dice: [6, 1]"));
            assertTrue(message.contains("Defense won"));
            assertEquals(NotificationType.WILDLIFE_COMBAT,
                    state.getNotificationCenter().getNotifications().get(0).type());
        }
    }

    @Test
    void losingDefenseTakes35HpInSwordArcherCavalryOrderNotCivilianOrBuilding() {
        GameState state = game();
        Worker worker = new Worker(state.getPlayerId(), hex(state, 2));
        Archer archer = new Archer(state.getPlayerId(), hex(state, 2));
        Cavalry cavalry = new Cavalry(state.getPlayerId(), hex(state, 2));
        Swordsman sword = new Swordsman(state.getPlayerId(), hex(state, 2));
        for (Unit unit : List.of(worker, archer, cavalry, sword)) assertTrue(state.addUnit(unit));
        Farm farm = new Farm(state.getPlayerId());
        assertTrue(farm.placeOn(hex(state, 2)));
        Bear bear = addBear(state);
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 1, 2));
        new BearBehaviorService().process(state, dice::removeFirst);
        assertEquals(65, sword.getHitPoints());
        assertEquals(100, worker.getHitPoints());
        assertEquals(100, archer.getHitPoints());
        assertEquals(100, cavalry.getHitPoints());
        assertEquals(100, farm.getHitPoints());
        assertEquals(120, bear.getHitPoints());
        assertEquals(1, sword.getActionPoints());
        assertEquals(1, archer.getActionPoints());
        assertEquals(3, cavalry.getActionPoints());
        assertEquals(4, worker.getActionPoints());
    }

    @Test
    void exhaustedGuardStillDefendsAndWallBonusCanWinATie() {
        GameState state = game();
        Swordsman guard = new Swordsman(state.getPlayerId(), hex(state, 2));
        guard.decreaseActionPoints(2);
        assertTrue(state.addUnit(guard));
        Bear bear = addBear(state);
        assertTrue(state.getGameMap().getEdge(hex(state, 1), hex(state, 2)).orElseThrow()
                .placeWall(new Wall(state.getPlayerId()), hex(state, 2)));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 4, 1));
        new BearBehaviorService().process(state, dice::removeFirst);
        assertFalse(bear.isAlive());
        assertEquals(0, guard.getActionPoints());
        assertEquals(100, guard.getHitPoints());
    }

    @Test
    void bearCanMoveOnlyOnePlainHexAndCannotAttackInTheSameTurn() {
        GameState state = game();
        Worker worker = new Worker(state.getPlayerId(), hex(state, 3));
        assertTrue(state.addUnit(worker));
        Bear bear = addBear(state);
        new BearBehaviorService().process(state);
        assertSame(hex(state, 2), bear.getCurrentHex());
        assertEquals(0, bear.getActionPoints());
        assertEquals(100, worker.getHitPoints());
        state.advanceTurn();
        new BearBehaviorService().process(state);
        assertEquals(65, worker.getHitPoints());
    }

    @Test
    void unaffordableWinterForestIsNotDiscountedAndMovementDoesNotRevealFog() {
        GameState state = game();
        Worker worker = new Worker(state.getPlayerId(), hex(state, 3));
        assertTrue(state.addUnit(worker));
        Bear bear = addBear(state);
        state.getClimateState().advanceSeasonAfter(10);
        state.getClimateState().advanceSeasonAfter(20);
        state.getClimateState().advanceSeasonAfter(30);
        hex(state, 2).setTerrainType(TerrainType.FOREST);
        new BearBehaviorService().process(state);
        assertSame(hex(state, 1), bear.getCurrentHex());
        assertEquals(1, bear.getActionPoints());
        assertEquals(100, worker.getHitPoints());
        hex(state, 2).setTerrainType(TerrainType.PLAINS);
        hex(state, 2).setDiscovered(false);
        state.getClimateState().advanceSeasonAfter(40);
        state.advanceTurn();
        new BearBehaviorService().process(state);
        assertSame(hex(state, 2), bear.getCurrentHex());
        assertFalse(hex(state, 2).isDiscovered());
        assertEquals(100, worker.getHitPoints());
    }

    @Test
    void bearCanUseOnlyOnePlainStepAndRetreatsWhenNoTargetRemainsNearDen() {
        GameState state = game();
        Worker worker = new Worker(state.getPlayerId(), hex(state, 4));
        assertTrue(state.addUnit(worker));
        Bear bear = addBear(state);
        new BearBehaviorService().process(state);
        assertSame(hex(state, 2), bear.getCurrentHex());
        assertEquals(0, bear.getActionPoints());
        assertEquals(100, worker.getHitPoints());
        assertTrue(worker.move(hex(state, 5), 1, state.getGameMap().getGrid()));
        state.advanceTurn();
        new BearBehaviorService().process(state);
        assertFalse(state.getActiveUnits().contains(bear));
        assertFalse(hex(state, 2).containsUnit(bear));
    }

    @Test
    void playerWinningCombatRollDealsVisiblePhysicalDamageToBear() {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = new Swordsman(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(sword));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 1));
        var result = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(hex(state, 2), hex(state, 1));
        assertTrue(result.successful());
        assertTrue(bear.isAlive());
        assertEquals(85, bear.getHitPoints());
        assertTrue(result.message().contains("85/120 HP remain"));
        assertTrue(result.defeatedUnitIds().isEmpty());
        assertEquals(100, sword.getHitPoints());
        assertEquals(1, sword.getActionPoints());
    }

    @Test
    void fourWinningSwordAttacksReduceBearHpUntilItIsDefeated() {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = new Swordsman(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(sword));
        int[] expectedHitPoints = {85, 50, 15, 0};

        for (int attack = 0; attack < expectedHitPoints.length; attack++) {
            if (attack == 2) {
                state.advanceTurn();
                sword.resetActionPoints();
            }
            ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 1));
            var result = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain())
                    .attackUnits(hex(state, 2), hex(state, 1));
            assertTrue(result.successful());
            assertEquals(expectedHitPoints[attack], bear.getHitPoints());
            if (attack < expectedHitPoints.length - 1) {
                assertTrue(bear.isAlive());
                assertTrue(result.defeatedUnitIds().isEmpty());
            } else {
                assertFalse(bear.isAlive());
                assertEquals(List.of(bear.getId()), result.defeatedUnitIds());
                assertTrue(state.findUnit(bear.getId()).isEmpty());
            }
        }
    }

    @Test
    void preparingBearCanBeAttackedButCannotCounterattack() {
        GameState state = game();
        hex(state, 1).setTerrainType(TerrainType.FOREST);
        Bear bear = new Bear(state.getClimateState().getWildlifeOwnerId(),
                hex(state, 1), hex(state, 1), state.getCurrentTurn());
        Swordsman sword = new Swordsman(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(bear));
        assertTrue(state.addUnit(sword));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(1, 6));

        var result = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(hex(state, 2), hex(state, 1));

        assertTrue(result.successful());
        assertEquals(100, sword.getHitPoints());
        assertEquals(120, bear.getHitPoints());
        assertTrue(result.message().contains("still emerging"));
    }

    @Test
    void saveBeforeBattleReplaysTheSameDiceDamageAndRandomState() throws Exception {
        GameState state = game();
        Swordsman guard = new Swordsman(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(guard));
        addBear(state);
        GameState loaded = roundTrip(state);
        new BearBehaviorService().process(state);
        new BearBehaviorService().process(loaded);
        assertEquals(state.getNotificationCenter().getNotifications(), loaded.getNotificationCenter().getNotifications());
        assertEquals(state.getRandomSource().getState(), loaded.getRandomSource().getState());
        assertEquals(guard.getHitPoints(), loaded.findUnit(guard.getId()).orElseThrow().getHitPoints());
        assertEquals(state.getActiveUnits().size(), loaded.getActiveUnits().size());
    }

    @Test
    void threeNearbyUnitsSpawnOnlyTwoBearsOnForestAndCooldownBlocksAnotherEvent() {
        GameState state = game();
        hex(state, 1).setTerrainType(TerrainType.FOREST);
        for (int column : List.of(2, 3, 4)) {
            assertTrue(state.addUnit(new Worker(state.getPlayerId(), hex(state, column))));
        }
        BearAttackDisaster disaster = new BearAttackDisaster();
        assertTrue(disaster.trigger(state, BearAttackDisaster.MINIMUM_TURN - 1).isEmpty());
        var event = disaster.trigger(state, BearAttackDisaster.MINIMUM_TURN).orElseThrow();
        List<Bear> bears = state.getActiveUnits().stream().filter(Bear.class::isInstance).map(Bear.class::cast).toList();
        assertEquals(2, bears.size());
        bears.forEach(bear -> assertSame(hex(state, 1), bear.getCurrentHex()));
        state.getClimateState().recordDisaster(event);
        assertTrue(disaster.trigger(state, BearAttackDisaster.MINIMUM_TURN + 1).isEmpty());
        assertEquals(2, state.getActiveUnits().stream().filter(Bear.class::isInstance).count());
    }

    @Test
    void legacyHealthMigrationPreservesWoundsApAndDeath() throws Exception {
        Swordsman sword = new Swordsman(OwnerId.create(), null);
        setUnitField(sword, "maxHitPoints", 1);
        setUnitField(sword, "hitPoints", 1);
        sword.decreaseActionPoints(1);
        Swordsman restoredSword = roundTrip(sword);
        assertEquals(100, restoredSword.getHitPoints());
        assertEquals(1, restoredSword.getActionPoints());
        Cavalry cavalry = new Cavalry(OwnerId.create(), null);
        setUnitField(cavalry, "maxHitPoints", 2);
        setUnitField(cavalry, "hitPoints", 1);
        Cavalry restoredCavalry = roundTrip(cavalry);
        assertEquals(50, restoredCavalry.getHitPoints());
        assertEquals(1, restoredCavalry.getRemainingCombatHits());
        sword.consume();
        assertFalse(((Swordsman) roundTrip(sword)).isAlive());
        assertEquals(0, ((Swordsman) roundTrip(sword)).getHitPoints());
    }

    @Test
    void legacyTwoApBearIsClampedToTheNewOneApBudgetWhenLoaded() throws Exception {
        Bear bear = new Bear(OwnerId.create(), null, null);
        setUnitField(bear, "maxActionPoints", 2);
        setUnitField(bear, "actionPoints", 2);

        Bear restored = roundTrip(bear);

        assertEquals(1, restored.getMaxActionPoints());
        assertEquals(1, restored.getActionPoints());
        restored.decreaseActionPoints(1);
        restored.resetActionPoints();
        assertEquals(1, restored.getActionPoints());
    }

    private Bear addBear(GameState state) {
        hex(state, 1).setTerrainType(TerrainType.FOREST);
        Bear bear = new Bear(state.getClimateState().getWildlifeOwnerId(), hex(state, 1), hex(state, 1));
        assertTrue(state.addUnit(bear));
        return bear;
    }

    private void setUnitField(Unit unit, String name, int value) throws Exception {
        Field field = Unit.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setInt(unit, value);
    }
}
