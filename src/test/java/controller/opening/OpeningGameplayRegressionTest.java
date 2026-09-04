package controller.opening;

import controller.GameInitializer;
import controller.TurnController;

import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.turn.TurnContext;
import controller.turn.system.BuildingEconomySystem;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.Farm;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.generator.MapGenerator;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Unit;
import model.units.UnitType;
import model.units.Worker;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpeningGameplayRegressionTest {
    @Test
    void legacyCivilianBudgetsRefreshOnlyAtTheNextTurnWithoutChangingTheirIdentity() throws Exception {
        for (UnitType type : List.of(UnitType.BUILDER, UnitType.WORKER, UnitType.BORDER_EXPANDER, UnitType.EXPLORER)) {
            Unit original = type.create(OwnerId.create(), null);
            var oldBudget = Unit.class.getDeclaredField("maxActionPoints");
            oldBudget.setAccessible(true);
            oldBudget.setInt(original, type == UnitType.EXPLORER ? 4 : 2);
            original.decreaseActionPoints(original.getActionPoints());
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
                output.writeObject(original);
            }
            Unit loaded;
            try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                loaded = (Unit) input.readObject();
            }
            assertEquals(original.getId(), loaded.getId());
            assertEquals(original.getOwnerId(), loaded.getOwnerId());
            assertEquals(0, loaded.getActionPoints());
            loaded.resetActionPoints();
            assertEquals(type == UnitType.EXPLORER ? 5 : 4, loaded.getActionPoints());
        }
    }

    @Test
    void civiliansCanReachOrdinaryMountainsIncludingWinterRiverCrossings() {
        for (UnitType type : List.of(UnitType.BUILDER, UnitType.WORKER, UnitType.BORDER_EXPANDER)) {
            GameState state = fixture(TerrainType.MOUNTAIN, ResourceType.IRON);
            Unit unit = type.create(state.getPlayerId(), state.getGameMap().getHex(0, 0));
            assertTrue(state.addUnit(unit));
            Hex target = state.getGameMap().getHex(0, 1);
            state.getGameMap().getEdges().get(0).setRiver(true);
            for (int turn : List.of(10, 20, 30)) state.getClimateState().advanceSeasonAfter(turn);
            MovementController movement = new MovementController(state);

            assertTrue(movement.getMovementAvailability(unit, target).available(), type.toString());
            assertEquals(4, movement.getMovementAvailability(unit, target).actionPointCost());
            assertTrue(movement.moveUnit(unit, target));
            assertEquals(unit.getMaxActionPoints() - 4, unit.getActionPoints());
        }
    }

    @Test
    void starvingBuilderCanReachForestButCannotIgnoreAnExhaustedBudgetOrMountainRange() {
        GameState state = fixture(TerrainType.FOREST, ResourceType.WOOD);
        Builder builder = new Builder(state.getPlayerId(), state.getGameMap().getHex(0, 0));
        assertTrue(state.addUnit(builder));
        builder.applyStarvationPenalty();
        MovementController movement = new MovementController(state);
        Hex forest = state.getGameMap().getHex(0, 1);
        assertTrue(movement.moveUnit(builder, forest));
        builder.decreaseActionPoints(builder.getActionPoints());
        assertFalse(movement.moveUnit(builder, state.getGameMap().getHex(0, 0)));
        builder.resetActionPoints();
        state.getGameMap().getHex(0, 0).setTerrainType(TerrainType.MOUNTAIN_RANGE);
        assertFalse(movement.moveUnit(builder, state.getGameMap().getHex(0, 0)));
    }

    @Test
    void everyOpeningHasTwoFarmSitesAndAllExtractionResourcesInsideItsInitialTerritory() {
        for (long seed = 0; seed < 100; seed++) {
            Hex[][] map = new MapGenerator(new DeterministicRandom(seed)).generateMap();
            List<Hex> territory = HexUtils.getNeighbors(map.length / 2, map[0].length / 2, map);
            assertTrue(territory.stream().filter(BuildingType.FARM::isPlacementValid).count() >= 2,
                    "Food seed " + seed);
            assertTrue(territory.stream().anyMatch(BuildingType.LUMBER_MILL::isPlacementValid), "Wood seed " + seed);
            assertTrue(territory.stream().anyMatch(BuildingType.STONE_MINE::isPlacementValid), "Stone seed " + seed);
            assertTrue(territory.stream().anyMatch(BuildingType.IRON_MINE::isPlacementValid), "Iron seed " + seed);
            for (Hex[] row : map) {
                for (Hex hex : row) {
                    if (hex.getTerrainType().isImpassable()) {
                        assertTrue(hex.getResourceType() == null || hex.getResourceType() == ResourceType.NONE);
                    }
                }
            }
        }
    }

    @Test
    void zeroStockFarmCanUseTownHallWoodRegardlessOfMapIterationOrder() {
        OwnerId owner = OwnerId.create();
        Hex farmHex = hex(0, TerrainType.GRASSLAND, ResourceType.FOOD);
        Hex townHex = hex(1, TerrainType.PLAINS, ResourceType.NONE);
        TownHall town = new TownHall(owner, 100, 10);
        assertTrue(town.placeOn(townHex));
        Farm farm = new Farm(owner);
        assertTrue(farm.placeOn(farmHex));
        Worker worker = new Worker(owner, farmHex);
        assertTrue(farm.stationWorker(worker, 1));
        GameState state = new GameState(new GameMap(new Hex[][]{{farmHex, townHex}}), owner,
                new DeterministicRandom(91), town, List.of(worker));

        new BuildingEconomySystem().onTurnEvent(new TurnContext(state, 1));

        assertEquals(6, town.getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(2, town.getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(4, farm.getLastTurnYield());
    }

    @Test
    void springDoesNotProduceFoodInAnEmptyOrDepletedFarm() {
        for (boolean depleted : List.of(false, true)) {
            GameState state = fixture(TerrainType.GRASSLAND, ResourceType.FOOD);
            Hex farmHex = state.getGameMap().getHex(0, 1);
            Farm farm = new Farm(state.getPlayerId());
            assertTrue(farm.placeOn(farmHex));
            if (depleted) {
                farmHex.setResourceCapacity(0);
                Worker worker = new Worker(state.getPlayerId(), farmHex);
                assertTrue(state.addUnit(worker));
                assertTrue(farm.stationWorker(worker, 1));
            }
            new BuildingEconomySystem().onTurnEvent(new TurnContext(state, 1));
            assertEquals(1, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        }
    }

    @Test
    void starterCanBuildAndStaffFarmThenRecoverFromStarvationWithoutCheating() {
        for (long seed : List.of(0L, 1L, 8101L)) {
            GameState state = new GameInitializer().setupNewGame(seed);
            assertEquals(5, state.getPlayerUnits().size());
            assertTrue(state.getPlayerUnits().stream().allMatch(unit -> unit.getCurrentHex().isDiscovered()));
            assertTrue(state.getPlayerTownHall().getTreasury().consumeResource(ResourceType.FOOD, 50));
            new TurnController(state).endTurn();
            assertTrue(state.getFoodSecurityState().isStarving());
            Hex farmHex = state.getGameMap().getAllHexes().stream().filter(Hex::isInsideBorder)
                    .filter(BuildingType.FARM::isPlacementValid).findFirst().orElseThrow();
            Builder builder = state.getPlayerUnits().stream().filter(Builder.class::isInstance)
                    .map(Builder.class::cast).findFirst().orElseThrow();
            List<Worker> workers = state.getPlayerUnits().stream().filter(Worker.class::isInstance)
                    .map(Worker.class::cast).toList();
            MovementController movement = new MovementController(state);
            moveViaTown(state, movement, builder, farmHex);
            if (builder.getActionPoints() < 1) new TurnController(state).endTurn();
            assertTrue(new BuilderController(state).constructBuilding(builder, BuildingType.FARM,
                    state.getPlayerTownHall().getTreasury(), state.getPlayerTownHall().getTechnologyManager(), 1));
            for (Worker worker : workers) {
                moveViaTown(state, movement, worker, farmHex);
                if (worker.getActionPoints() < 1) new TurnController(state).endTurn();
                assertTrue(new WorkerController().stationWorker(worker, 1));
            }
            new TurnController(state).endTurn();

            assertFalse(state.getFoodSecurityState().isStarving(), "seed " + seed);
            assertTrue(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) > 0);
        }
    }

    @Test
    void oneStaffedFarmCreatesVisibleStoredFoodGrowthDuringTheOpeningSpring() {
        for (long seed : List.of(0L, 1L, 8101L)) {
            GameState state = new GameInitializer().setupNewGame(seed);
            Hex farmHex = state.getGameMap().getAllHexes().stream().filter(Hex::isInsideBorder)
                    .filter(BuildingType.FARM::isPlacementValid).findFirst().orElseThrow();
            Builder builder = state.getPlayerUnits().stream().filter(Builder.class::isInstance)
                    .map(Builder.class::cast).findFirst().orElseThrow();
            Worker worker = state.getPlayerUnits().stream().filter(Worker.class::isInstance)
                    .map(Worker.class::cast).findFirst().orElseThrow();
            MovementController movement = new MovementController(state);
            moveViaTown(state, movement, builder, farmHex);
            if (builder.getActionPoints() < 1) new TurnController(state).endTurn();
            assertTrue(new BuilderController(state).constructBuilding(builder, BuildingType.FARM,
                    state.getPlayerTownHall().getTreasury(), state.getPlayerTownHall().getTechnologyManager(), 1));
            Farm farm = (Farm) farmHex.getBuilding();
            moveViaTown(state, movement, worker, farmHex);
            if (worker.getActionPoints() < 1) new TurnController(state).endTurn();
            assertTrue(new WorkerController().stationWorker(worker, 1));
            int foodBeforeProduction = state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD);

            new TurnController(state).endTurn();

            assertEquals(foodBeforeProduction + 1,
                    state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD), "seed " + seed);
            assertEquals(4, farm.getLastTurnYield());
        }
    }

    @Test
    void borderExpanderFinishesAfterFiveRealTurnsAndAdvancedUnitsKeepTheirPrerequisites() {
        GameState state = new GameInitializer().setupNewGame(8101L);
        ProductionController production = new ProductionController(state);
        for (UnitType type : List.of(UnitType.WORKER, UnitType.BUILDER, UnitType.EXPLORER,
                UnitType.BORDER_EXPANDER, UnitType.SWORDSMAN)) {
            assertTrue(production.getUnitAvailability(type).available(), type.toString());
        }
        assertFalse(production.getUnitAvailability(UnitType.ARCHER).available());
        assertFalse(production.getUnitAvailability(UnitType.CAVALRY).available());
        assertFalse(production.getUnitAvailability(UnitType.CATAPULT).available());
        assertTrue(production.queueUnit(UnitType.BORDER_EXPANDER));
        for (int turn = 1; turn <= 5; turn++) {
            assertTrue(state.getPlayerUnits().stream().noneMatch(BorderExpander.class::isInstance));
            new TurnController(state).endTurn();
        }
        BorderExpander expander = state.getPlayerUnits().stream().filter(BorderExpander.class::isInstance)
                .map(BorderExpander.class::cast).findFirst().orElseThrow();
        assertTrue(expander.getCurrentHex().isDiscovered());
        assertTrue(state.getPlayerTownHall().getProductionQueue().canAcceptCommand());
    }

    private void moveViaTown(GameState state, MovementController movement, Unit unit, Hex target) {
        if (unit.getCurrentHex() == target) return;
        Hex town = state.getPlayerTownHall().getCurrentHex();
        if (unit.getCurrentHex() != town) {
            if (!movement.getMovementAvailability(unit, town).available()) new TurnController(state).endTurn();
            assertTrue(movement.moveUnit(unit, town));
        }
        if (!movement.getMovementAvailability(unit, target).available()) new TurnController(state).endTurn();
        assertTrue(movement.moveUnit(unit, target));
    }

    private GameState fixture(TerrainType terrain, ResourceType resource) {
        OwnerId owner = OwnerId.create();
        Hex townHex = hex(0, TerrainType.PLAINS, ResourceType.NONE);
        Hex target = hex(1, terrain, resource);
        TownHall town = new TownHall(owner, 100, 10);
        assertTrue(town.placeOn(townHex));
        return new GameState(new GameMap(new Hex[][]{{townHex, target}}), owner,
                new DeterministicRandom(91), town, new ArrayList<>());
    }

    private Hex hex(int column, TerrainType terrain, ResourceType resource) {
        Hex hex = new Hex(0, column, 500, terrain, resource);
        hex.setDiscovered(true);
        hex.setInsideBorder(true);
        return hex;
    }
}
