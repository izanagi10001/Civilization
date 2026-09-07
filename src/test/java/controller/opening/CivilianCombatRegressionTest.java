package controller.opening;

import model.buildings.Farm;
import model.buildings.TownHall;
import model.combat.CombatResolver;
import model.combat.CombatTargetType;
import model.combat.damage.MilitaryDamageChain;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.behavior.AggressiveTribeBehaviorStrategy;
import model.tribe.behavior.TribeTurnAction;
import model.units.MilitaryUnit;
import model.units.Swordsman;
import model.units.Unit;
import model.units.UnitType;
import model.units.Worker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CivilianCombatRegressionTest {
    @Test
    void everyCivilianTypeTakesHpDamageAndAttackCostsExactlyOneAp() {
        for (UnitType type : List.of(UnitType.BUILDER, UnitType.WORKER, UnitType.EXPLORER, UnitType.BORDER_EXPANDER)) {
            GameState state = fixture();
            MilitaryUnit attacker = new Swordsman(state.getPlayerId(), hex(state, 1));
            Unit target = type.create(OwnerId.create(), hex(state, 2));
            assertTrue(state.addUnit(attacker));
            assertTrue(state.addUnit(target));
            var result = new CombatResolver(state).attackUnits(hex(state, 1), hex(state, 2));
            assertTrue(result.successful(), type.name());
            assertEquals(CombatTargetType.CIVILIAN, result.targetType());
            assertEquals(90, target.getHitPoints());
            assertEquals(10, result.defenderHitsTaken());
            assertEquals(attacker.getMaxActionPoints() - 1, attacker.getActionPoints());
            assertEquals(target.getMaxActionPoints(), target.getActionPoints());
        }
    }

    @Test
    void killingCivilianRemovesItFromMapAndActiveRosterImmediately() {
        GameState state = fixture();
        Swordsman attacker = new Swordsman(state.getPlayerId(), hex(state, 1));
        Worker target = new Worker(OwnerId.create(), hex(state, 2));
        assertTrue(state.addUnit(attacker));
        assertTrue(state.addUnit(target));
        target.applyDamage(95);
        var result = new CombatResolver(state).attackUnits(hex(state, 1), hex(state, 2));
        assertTrue(result.successful());
        assertEquals(5, result.defenderHitsTaken());
        assertEquals(List.of(target.getId()), result.defeatedUnitIds());
        assertEquals(0, target.getHitPoints());
        assertFalse(target.isAlive());
        assertNull(target.getCurrentHex());
        assertTrue(hex(state, 2).getUnits().isEmpty());
        assertFalse(state.getActiveUnits().contains(target));
    }

    @Test
    void militaryDefendersKeepPriorityAndCivilianIsNotDamagedInTheirBattle() {
        GameState state = fixture();
        OwnerId enemy = OwnerId.create();
        assertTrue(state.addUnit(new Swordsman(state.getPlayerId(), hex(state, 1))));
        assertTrue(state.addUnit(new Swordsman(enemy, hex(state, 2))));
        Worker civilian = new Worker(enemy, hex(state, 2));
        assertTrue(state.addUnit(civilian));
        var result = new CombatResolver(state, () -> 6, new MilitaryDamageChain())
                .attackUnits(hex(state, 1), hex(state, 2));
        assertTrue(result.successful());
        assertEquals(CombatTargetType.UNIT_STACK, result.targetType());
        assertFalse(result.comparisons().isEmpty());
        assertEquals(100, civilian.getHitPoints());
    }

    @Test
    void friendlyOutOfRangeAndApExhaustedAttacksCannotDealDamage() {
        GameState state = fixture();
        Swordsman attacker = new Swordsman(state.getPlayerId(), hex(state, 1));
        Worker friend = new Worker(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(attacker));
        assertTrue(state.addUnit(friend));
        CombatResolver combat = new CombatResolver(state);
        assertFalse(combat.attackUnits(hex(state, 1), hex(state, 2)).successful());
        assertEquals(attacker.getMaxActionPoints(), attacker.getActionPoints());
        friend.consume();
        Worker enemy = new Worker(OwnerId.create(), hex(state, 2));
        assertTrue(state.addUnit(enemy));
        assertFalse(combat.attackUnitsFor(OwnerId.create(), hex(state, 1), hex(state, 2)).successful());
        assertFalse(combat.attackUnits(hex(state, 1), hex(state, 4)).successful());
        attacker.decreaseActionPoints(attacker.getActionPoints());
        assertFalse(combat.attackUnits(hex(state, 1), hex(state, 2)).successful());
        assertEquals(100, enemy.getHitPoints());
    }

    @Test
    void protectingBuildingMustBeDestroyedBeforeCivilianCanBeTargeted() {
        GameState state = fixture();
        Swordsman attacker = new Swordsman(state.getPlayerId(), hex(state, 1));
        OwnerId enemy = OwnerId.create();
        Worker worker = new Worker(enemy, hex(state, 2));
        Farm farm = new Farm(enemy);
        assertTrue(farm.placeOn(hex(state, 2)));
        assertTrue(state.addUnit(attacker));
        assertTrue(state.addUnit(worker));
        var result = new CombatResolver(state).attackUnits(hex(state, 1), hex(state, 2));
        assertFalse(result.successful());
        assertTrue(result.message().contains("building"));
        assertEquals(attacker.getMaxActionPoints(), attacker.getActionPoints());
        assertEquals(100, worker.getHitPoints());
    }

    @Test
    void deadWorkerImmediatelyVacatesFacilityAndCannotProduceFromBeyondTheGrave() {
        GameState state = fixture();
        Farm farm = new Farm(state.getPlayerId());
        assertTrue(farm.placeOn(hex(state, 2)));
        Worker worker = new Worker(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(worker));
        assertTrue(farm.stationWorker(worker, 1));
        assertTrue(farm.produceResources() > 0);
        worker.applyDamage(worker.getHitPoints());
        state.purgeDeadUnits();
        assertTrue(farm.getStationedWorkers().isEmpty());
        assertFalse(worker.isWorking());
        assertNull(worker.getWorkplace());
        assertEquals(0, farm.produceResources());
        assertFalse(state.getActiveUnits().contains(worker));
    }

    @Test
    void hostileTribeActuallyDamagesAnUnguardedCivilianThroughItsAi() {
        GameState base = fixture();
        Tribe tribe = new Tribe("Attack regression", TribeType.WARRIOR, hex(base, 4));
        GameState state = new GameState(base.getGameMap(), base.getPlayerId(), base.getRandomSource(),
                base.getPlayerTownHall(), List.of(), List.of(tribe));
        tribe.declareWar();
        Worker worker = new Worker(state.getPlayerId(), hex(state, 2));
        Swordsman guardian = new Swordsman(tribe.getOwnerId(), hex(state, 3));
        assertTrue(state.addUnit(worker));
        assertTrue(state.addUnit(guardian));
        TribeTurnAction action = new AggressiveTribeBehaviorStrategy().execute(tribe, state, 1);
        assertEquals(TribeTurnAction.PLAYER_ATTACKED, action);
        assertEquals(90, worker.getHitPoints());
    }

    private Hex hex(GameState state, int column) {
        return state.getGameMap().getHex(0, column);
    }

    private GameState fixture() {
        OwnerId owner = OwnerId.create();
        Hex[] row = new Hex[5];
        for (int column = 0; column < row.length; column++) {
            row[column] = new Hex(0, column, 500, TerrainType.GRASSLAND, ResourceType.FOOD);
            row[column].setDiscovered(true);
        }
        TownHall town = new TownHall(owner, 100, 10);
        assertTrue(town.placeOn(row[0]));
        return new GameState(new GameMap(new Hex[][]{row}), owner, new DeterministicRandom(18), town, List.of());
    }
}
