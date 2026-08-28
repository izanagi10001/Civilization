package controller.rules;

import controller.GameInitializer;
import controller.movement.MovementController;
import controller.production.ProductionController;
import model.buildings.Farm;
import model.buildings.TownHallLevel;
import model.combat.CombatResolver;
import model.combat.damage.MilitaryDamageChain;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.units.*;
import org.junit.jupiter.api.Test;
import util.save.GameStateValidator;

import java.util.ArrayDeque;
import java.util.List;

import static controller.rules.RulesFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class StackRulesRegressionTest {
    @Test
    void startingRosterMatchesPhaseOneExactly() {
        GameState state = new GameInitializer().setupNewGame(28_082_026L);
        assertEquals(5, state.getPlayerUnits().size());
        assertEquals(2, state.getPlayerUnits().stream().filter(Builder.class::isInstance).count());
        assertEquals(2, state.getPlayerUnits().stream().filter(Worker.class::isInstance).count());
        assertEquals(1, state.getPlayerUnits().stream().filter(Explorer.class::isInstance).count());
        assertEquals(5, state.getPlayerUnits().stream().map(Unit::getCurrentHex).distinct().count());
        assertFalse(state.getPlayerUnits().stream().anyMatch(BorderExpander.class::isInstance));
    }

    @Test
    void fifthMilitaryUnitCanMoveInButThirdOfOneKindCannot() {
        GameState state = game();
        Hex stack = hex(state, 2);
        OwnerId owner = state.getPlayerId();
        List<Unit> occupants = List.of(new Swordsman(owner, stack), new Swordsman(owner, stack),
                new Archer(owner, stack), new Archer(owner, stack));
        occupants.forEach(unit -> assertTrue(state.addUnit(unit)));
        Cavalry cavalry = new Cavalry(owner, hex(state, 1));
        assertTrue(state.addUnit(cavalry));
        MovementController movement = new MovementController(state);
        assertTrue(movement.moveUnit(cavalry, stack));
        assertEquals(5, stack.getUnitCount());
        assertEquals(3, cavalry.getActionPoints());
        Swordsman extra = new Swordsman(owner, hex(state, 1));
        assertTrue(state.addUnit(extra));
        assertFalse(movement.moveUnit(extra, stack));
        assertEquals(2, extra.getActionPoints());
        assertSame(hex(state, 1), extra.getCurrentHex());
        assertFalse(stack.addUnit(cavalry));
        assertFalse(new Archer(OwnerId.create(), null).placeAt(stack));
    }

    @Test
    void completeArmyAndCatapultSurviveRoundTripWithOriginalIdsAndReferences() throws Exception {
        GameState state = game();
        assertTrue(state.getPlayerTownHall().upgradeTo(TownHallLevel.SETTLEMENT));
        Hex stack = hex(state, 1);
        OwnerId owner = state.getPlayerId();
        List<Unit> army = List.of(new Swordsman(owner, stack), new Swordsman(owner, stack),
                new Archer(owner, stack), new Archer(owner, stack), new Cavalry(owner, stack),
                new Catapult(owner, stack));
        army.forEach(unit -> assertTrue(state.addUnit(unit)));
        new GameStateValidator().requireValid(state);
        GameState loaded = roundTrip(state);
        new GameStateValidator().requireValid(loaded);
        assertEquals(6, hex(loaded, 1).getUnitCount());
        for (Unit unit : army) {
            Unit restored = loaded.findUnit(unit.getId()).orElseThrow();
            assertSame(hex(loaded, 1), restored.getCurrentHex());
            assertTrue(hex(loaded, 1).containsUnit(restored));
        }
    }

    @Test
    void productionCanSpawnFourthMilitaryWhenTheOnlySiteHasThreeOtherKinds() {
        GameState state = game();
        OwnerId owner = state.getPlayerId();
        Hex site = hex(state, 1);
        for (Unit unit : List.of(new Swordsman(owner, site), new Archer(owner, site), new Cavalry(owner, site))) {
            assertTrue(state.addUnit(unit));
        }
        for (int column = 2; column <= 6; column++) hex(state, column).setTerrainType(TerrainType.MOUNTAIN_RANGE);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.FOOD, 20);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 10);
        assertTrue(new ProductionController(state).queueUnit(UnitType.SWORDSMAN));
        for (int turn = 1; turn <= UnitType.SWORDSMAN.getRequiredTurns(); turn++) {
            state.getPlayerTownHall().progressProduction(state);
            state.advanceTurn();
        }
        assertEquals(4, site.getUnitCount());
        assertEquals(2, site.getUnits().stream().filter(Swordsman.class::isInstance).count());
        assertTrue(state.getPlayerTownHall().getProductionQueue().canAcceptCommand());
    }

    @Test
    void fiveSoldiersRollOnlyThreeKindsAndEachParticipantSpendsOneAp() {
        GameState state = game();
        OwnerId owner = state.getPlayerId();
        Hex origin = hex(state, 1);
        List<MilitaryUnit> army = List.of(new Swordsman(owner, origin), new Swordsman(owner, origin),
                new Archer(owner, origin), new Archer(owner, origin), new Cavalry(owner, origin));
        army.forEach(unit -> assertTrue(state.addUnit(unit)));
        Cavalry enemy = new Cavalry(OwnerId.create(), hex(state, 2));
        assertTrue(state.addUnit(enemy));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 5, 4, 1));
        var result = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(origin, hex(state, 2));
        assertTrue(result.successful());
        assertEquals(3, result.attackerRolls().size());
        assertTrue(dice.isEmpty());
        army.forEach(unit -> assertEquals(unit.getMaxActionPoints() - 1, unit.getActionPoints()));
        assertEquals(50, enemy.getHitPoints());
        assertEquals(1, enemy.getRemainingCombatHits());
    }

    @Test
    void multipleWorkersCanShareFarmButStaffingStillHonorsTwoWorkerCapacity() {
        GameState state = game();
        Farm farm = new Farm(state.getPlayerId());
        assertTrue(farm.placeOn(hex(state, 1)));
        Worker first = new Worker(state.getPlayerId(), hex(state, 1));
        Worker second = new Worker(state.getPlayerId(), hex(state, 1));
        Worker third = new Worker(state.getPlayerId(), hex(state, 1));
        for (Unit unit : List.of(first, second, third)) assertTrue(state.addUnit(unit));
        assertTrue(farm.stationWorker(first, 1));
        assertTrue(farm.stationWorker(second, 1));
        assertFalse(farm.stationWorker(third, 1));
        assertEquals(4, third.getActionPoints());
        assertEquals(3, hex(state, 1).getUnitCount());
        new GameStateValidator().requireValid(state);
    }
}
