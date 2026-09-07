package controller;

import controller.movement.PathFinder;
import controller.turn.TurnContext;
import controller.turn.system.HappinessSystem;
import controller.turn.system.UnitRefreshSystem;
import model.buildings.Farm;
import model.buildings.Monument;
import model.buildings.TownHall;
import model.climate.DisasterType;
import model.climate.ClimateState;
import model.climate.Season;
import model.disaster.BearAttackDisaster;
import model.disaster.BearBehaviorService;
import model.disaster.EarthquakeDisaster;
import model.disaster.FloodDisaster;
import model.entity.OwnerId;
import model.game.GameState;
import model.happiness.EmpireHappiness;
import model.happiness.HappinessStatus;
import model.map.GameMap;
import model.map.Hex;
import model.map.Road;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Bear;
import model.units.Builder;
import model.units.Explorer;
import model.units.Swordsman;
import model.units.Worker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClimateHappinessRegressionTest {
    @Test
    void disastersHaveAnOpeningGracePeriodAndOnlyOneRollPerTurn() {
        ClimateState climate = new ClimateState();
        for (int turn = 1; turn < ClimateState.FIRST_DISASTER_ROLL_TURN; turn++) {
            assertFalse(climate.canRollDisaster(turn));
        }
        assertTrue(climate.canRollDisaster(ClimateState.FIRST_DISASTER_ROLL_TURN));
        assertFalse(climate.canRollDisaster(ClimateState.FIRST_DISASTER_ROLL_TURN));
        assertTrue(climate.canRollDisaster(ClimateState.FIRST_DISASTER_ROLL_TURN + 1));
    }

    @Test
    void happinessUsesStableStateBoundariesAndIdempotentTurnBalances() {
        EmpireHappiness happiness = new EmpireHappiness();

        assertEquals(HappinessStatus.CONTENT, happiness.getStatus());
        assertTrue(happiness.applyTurnBalance(1, 3));
        assertEquals(HappinessStatus.GOLDEN_AGE, happiness.getStatus());
        assertFalse(happiness.applyTurnBalance(1, -100));
        happiness.adjustInstantly(-6);
        assertEquals(HappinessStatus.UNREST, happiness.getStatus());
        happiness.adjustInstantly(-2);
        assertEquals(HappinessStatus.REBELLION, happiness.getStatus());
        assertEquals(11, HappinessStatus.GOLDEN_AGE.adjustProduction(10));
        assertEquals(9, HappinessStatus.UNREST.adjustProduction(10));
    }

    @Test
    void monumentsAndTownDefenseDriveHappinessThroughTheEventBusSystem() {
        GameState state = fixture(3, 3);
        Hex monumentHex = state.getGameMap().getHex(0, 1);
        Monument monument = new Monument(state.getPlayerId());
        assertTrue(monument.placeOn(monumentHex));
        Swordsman guard = new Swordsman(state.getPlayerId(), state.getPlayerTownHall().getCurrentHex());
        assertTrue(state.addUnit(guard));

        new HappinessSystem().onTurnEvent(new TurnContext(state, 1));

        assertEquals(3, state.getHappiness().getScore());
        assertEquals(HappinessStatus.GOLDEN_AGE, state.getHappiness().getStatus());
        monument.destroy();
        new HappinessSystem().onTurnEvent(new TurnContext(state, 2));
        assertEquals(4, state.getHappiness().getScore());
    }

    @Test
    void rebellionReducesRefreshedActionPoints() {
        GameState state = fixture(2, 2);
        Explorer explorer = new Explorer(state.getPlayerId(), state.getGameMap().getHex(0, 1));
        assertTrue(state.addUnit(explorer));
        explorer.decreaseActionPoints(explorer.getActionPoints());
        state.getHappiness().adjustInstantly(-5);

        new UnitRefreshSystem().onTurnEvent(new TurnContext(state, 1));

        assertEquals(explorer.getMaxActionPoints() - 1, explorer.getActionPoints());
    }

    @Test
    void seasonsAdvanceEveryTenTurnsAndChangeMovementCosts() {
        GameState state = fixture(1, 3);
        Hex origin = state.getGameMap().getHex(0, 1);
        Hex destination = state.getGameMap().getHex(0, 2);
        origin.setTerrainType(TerrainType.COAST);
        destination.setTerrainType(TerrainType.SEA);
        origin.setDiscovered(true);
        destination.setDiscovered(true);
        Explorer explorer = new Explorer(state.getPlayerId(), origin);
        assertTrue(state.addUnit(explorer));
        state.getPlayerTownHall().getTechnologyManager().unlockTechnology(TechnologyType.SAILING);

        assertTrue(state.getClimateState().advanceSeasonAfter(10));
        assertEquals(Season.SUMMER, state.getClimateState().getSeason());
        assertTrue(state.getClimateState().advanceSeasonAfter(20));
        assertEquals(Season.AUTUMN, state.getClimateState().getSeason());
        assertEquals(2, PathFinder.getReachableHexes(state, explorer).get(destination));
        assertFalse(state.getClimateState().advanceSeasonAfter(20));
        assertTrue(state.getClimateState().advanceSeasonAfter(30));
        destination.setTerrainType(TerrainType.FOREST);
        assertEquals(Season.WINTER, state.getClimateState().getSeason());
        assertEquals(3, PathFinder.getReachableHexes(state, explorer).get(destination));
    }

    @Test
    void earthquakeDamagesUnitsAndStructuresButCannotDestroyTownHall() {
        GameState state = fixture(5, 5);
        Hex center = state.getPlayerTownHall().getCurrentHex();
        Builder builder = new Builder(state.getPlayerId(), state.getGameMap().getHex(2, 3));
        assertTrue(state.addUnit(builder));

        var event = new EarthquakeDisaster().triggerAt(state, 4, center);

        assertEquals(DisasterType.EARTHQUAKE, event.type());
        assertEquals(150, state.getPlayerTownHall().getHitPoints());
        assertEquals(90, builder.getHitPoints());
        state.getPlayerTownHall().applySiegeDamage(149);
        new EarthquakeDisaster().triggerAt(state, 5, center);
        assertEquals(1, state.getPlayerTownHall().getHitPoints());
    }

    @Test
    void autumnFloodDamagesAndSuspendsBuildingsDestroysRoadsAndZerosActionPoints() {
        GameState state = fixture(3, 3);
        state.getClimateState().advanceSeasonAfter(10);
        state.getClimateState().advanceSeasonAfter(20);
        Hex center = state.getGameMap().getHex(0, 1);
        Hex riverNeighbor = state.getGameMap().getHex(0, 2);
        state.getGameMap().getEdge(center, riverNeighbor).orElseThrow().setRiver(true);
        Farm farm = new Farm(state.getPlayerId());
        assertTrue(farm.placeOn(center));
        Road road = new Road(state.getPlayerId());
        assertTrue(road.placeOn(center));
        Builder builder = new Builder(state.getPlayerId(), center);
        assertTrue(state.addUnit(builder));
        FloodDisaster flood = new FloodDisaster();

        assertTrue(flood.canOccur(state, 21));
        var event = flood.triggerAt(state, 21, center);

        assertEquals(DisasterType.FLOOD, event.type());
        assertEquals(70, farm.getHitPoints());
        assertEquals(22, farm.getDisabledThroughTurn());
        assertFalse(center.hasRoad());
        assertEquals(80, builder.getHitPoints());
        assertEquals(0, builder.getActionPoints());
    }

    @Test
    void bearAttackSpawnsPersistentWildlifeThatPrioritizesCivilians() {
        GameState state = fixture(3, 4);
        Hex den = state.getGameMap().getHex(1, 0);
        den.setTerrainType(TerrainType.FOREST);
        Worker worker = new Worker(state.getPlayerId(), state.getGameMap().getHex(1, 1));
        assertTrue(state.addUnit(worker));
        BearAttackDisaster disaster = new BearAttackDisaster();

        assertFalse(disaster.canOccur(state, BearAttackDisaster.MINIMUM_TURN - 1));
        while (state.getCurrentTurn() < BearAttackDisaster.MINIMUM_TURN) state.advanceTurn();
        assertTrue(disaster.canOccur(state, state.getCurrentTurn()));
        var event = disaster.trigger(state, state.getCurrentTurn()).orElseThrow();
        state.getClimateState().recordDisaster(event);
        Bear bear = state.getActiveUnits().stream().filter(Bear.class::isInstance)
                .map(Bear.class::cast).findFirst().orElseThrow();
        new BearBehaviorService().process(state);

        assertEquals(100, worker.getHitPoints());
        state.advanceTurn();
        new BearBehaviorService().process(state);
        assertEquals(100, worker.getHitPoints());
        state.advanceTurn();
        new BearBehaviorService().process(state);
        assertEquals(65, worker.getHitPoints());
        assertTrue(bear.isAlive());
        assertEquals(DisasterType.BEAR_ATTACK, state.getClimateState().getLatestDisaster().orElseThrow().type());
        assertFalse(state.getClimateState().bearAttackIsOffCooldown(14));
        assertTrue(state.getClimateState().bearAttackIsOffCooldown(15));
    }

    @Test
    void savePreservesHappinessSeasonDisasterAndMapReferences(@TempDir Path tempDirectory) {
        GameState state = fixture(3, 3);
        state.getHappiness().adjustInstantly(3);
        state.getClimateState().advanceSeasonAfter(10);
        var event = new EarthquakeDisaster().triggerAt(state, 10, state.getGameMap().getHex(1, 1));
        state.getClimateState().recordDisaster(event);
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("stage8.dat"));

        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();

        assertEquals(3, loaded.getHappiness().getScore());
        assertEquals(HappinessStatus.GOLDEN_AGE, loaded.getHappiness().getStatus());
        assertEquals(Season.SUMMER, loaded.getClimateState().getSeason());
        assertEquals(DisasterType.EARTHQUAKE,
                loaded.getClimateState().getLatestDisaster().orElseThrow().type());
        assertSame(loaded.getGameMap().getHex(1, 1), loaded.getPlayerTownHall().getCurrentHex());
    }

    private static GameState fixture(int height, int width) {
        OwnerId ownerId = OwnerId.create();
        Hex[][] grid = new Hex[height][width];
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                grid[row][column] = new Hex(row, column, 500, TerrainType.PLAINS, ResourceType.FOOD);
                grid[row][column].setDiscovered(true);
            }
        }
        GameMap map = new GameMap(grid);
        TownHall townHall = new TownHall(ownerId, 1_000, 10);
        assertTrue(townHall.placeOn(grid[height / 2][width / 2]));
        return new GameState(map, ownerId, new DeterministicRandom(8_008L), townHall, List.of());
    }
}
