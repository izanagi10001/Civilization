package controller;

import controller.infrastructure.InfrastructureController;
import controller.movement.MovementController;
import model.buildings.Dock;
import model.buildings.Farm;
import model.buildings.LumberMill;
import model.buildings.Monument;
import model.buildings.StoneMine;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.entity.OwnerId;
import model.game.GameState;
import model.infrastructure.AdjacencyBonusCalculator;
import model.infrastructure.InfrastructureType;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.Worker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InfrastructureRegressionTest {
    @Test
    void generatedMapContainsStrategicTerrainRiversAndSafeStartingArea() {
        GameState state = new GameInitializer().setupNewGame(7_007L);
        GameMap map = state.getGameMap();
        Hex townHex = state.getPlayerTownHall().getCurrentHex();

        assertTrue(map.getAllHexes().stream().anyMatch(hex -> hex.getTerrainType() == TerrainType.SEA));
        assertTrue(map.getAllHexes().stream().anyMatch(hex -> hex.getTerrainType() == TerrainType.COAST));
        assertTrue(map.getAllHexes().stream().anyMatch(hex -> hex.getTerrainType() == TerrainType.MOUNTAIN));
        assertTrue(map.getAllHexes().stream().anyMatch(hex -> hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE));
        assertTrue(map.getEdges().stream().anyMatch(HexEdge::hasRiver));
        assertEquals(TerrainType.PLAINS, townHex.getTerrainType());
        assertEquals(5, state.getTribes().size());
    }

    @Test
    void sailingControlsEmbarkationAndMountainRangesRemainImpassable() {
        OwnerId ownerId = OwnerId.create();
        Hex land = hex(0, 0, TerrainType.PLAINS, null);
        Hex sea = hex(0, 1, TerrainType.SEA, null);
        Hex mountainRange = hex(0, 2, TerrainType.MOUNTAIN_RANGE, null);
        discover(land, sea, mountainRange);
        GameMap map = new GameMap(new Hex[][]{{land, sea, mountainRange}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(land));
        Builder builder = new Builder(ownerId, land);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(71L), townHall, List.of(builder));
        MovementController controller = new MovementController(state);

        assertFalse(controller.moveUnit(builder, sea));
        townHall.getTechnologyManager().unlockTechnology(TechnologyType.SAILING);
        assertTrue(controller.moveUnit(builder, sea));
        assertEquals(0, builder.getActionPoints());
        builder.resetActionPoints();
        assertFalse(controller.moveUnit(builder, mountainRange));
    }

    @Test
    void roadsAndWallsChargeExactCostsAndConsumeBuilderCapacity() {
        InfrastructureFixture fixture = infrastructureFixture();
        InfrastructureController controller = new InfrastructureController(fixture.state());
        Builder roadBuilder = new Builder(fixture.ownerId(), fixture.roadHex());
        fixture.state().addUnit(roadBuilder);
        int initialWood = fixture.townHall().getTreasury().getAmount(ResourceType.WOOD);
        int initialStone = fixture.townHall().getTreasury().getAmount(ResourceType.STONE);

        assertTrue(controller.buildRoad(roadBuilder));
        assertTrue(fixture.roadHex().hasRoad());
        assertEquals(initialWood - InfrastructureType.ROAD.getCost().get(ResourceType.WOOD),
                fixture.townHall().getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(initialStone - InfrastructureType.ROAD.getCost().get(ResourceType.STONE),
                fixture.townHall().getTreasury().getAmount(ResourceType.STONE));
        assertEquals(roadBuilder.getMaxActionPoints() - 1, roadBuilder.getActionPoints());
        assertEquals(2, roadBuilder.getCharges());

        Builder wallBuilder = new Builder(fixture.ownerId(), fixture.wallOrigin());
        fixture.state().addUnit(wallBuilder);
        assertTrue(controller.buildWall(wallBuilder, fixture.wallTarget()));
        HexEdge edge = fixture.state().getGameMap().getEdge(fixture.wallOrigin(), fixture.wallTarget()).orElseThrow();
        assertTrue(edge.getWall().isPresent());
        assertEquals(2, edge.getDefenseBonus(fixture.wallOrigin(), fixture.ownerId()));
        assertEquals(initialWood - 10, fixture.townHall().getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(initialStone - 17, fixture.townHall().getTreasury().getAmount(ResourceType.STONE));
    }

    @Test
    void demolitionRequiresOwnershipReleasesWorkersAndNeverRefunds() {
        InfrastructureFixture fixture = infrastructureFixture();
        Farm farm = new Farm(fixture.ownerId());
        assertTrue(farm.placeOn(fixture.roadHex()));
        Worker worker = new Worker(fixture.ownerId(), fixture.roadHex());
        Builder builder = new Builder(fixture.ownerId(), fixture.roadHex());
        assertTrue(farm.stationWorker(worker, 1));
        GameState state = new GameState(fixture.state().getGameMap(), fixture.ownerId(),
                new DeterministicRandom(73L), fixture.townHall(), List.of(worker, builder));
        InfrastructureController controller = new InfrastructureController(state);
        int woodBefore = state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD);
        int stoneBefore = state.getPlayerTownHall().getTreasury().getAmount(ResourceType.STONE);

        assertFalse(controller.demolishBuilding(builder, fixture.townHall()));
        assertTrue(controller.demolishBuilding(builder, farm));
        assertNull(fixture.roadHex().getBuilding());
        assertFalse(worker.isWorking());
        assertEquals(woodBefore, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(stoneBefore, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.STONE));
        assertEquals(builder.getMaxActionPoints() - 1, builder.getActionPoints());
    }

    @Test
    void adjacencyBonusesAreExactAndRecalculateAfterChanges() {
        OwnerId ownerId = OwnerId.create();
        Hex[][] grid = grid(3, 3, TerrainType.PLAINS);
        grid[0][2].setTerrainType(TerrainType.SEA);
        grid[1][0].setTerrainType(TerrainType.MOUNTAIN);
        grid[2][1].setTerrainType(TerrainType.MOUNTAIN);
        GameMap map = new GameMap(grid);
        Farm firstFarm = new Farm(ownerId);
        Farm secondFarm = new Farm(ownerId);
        LumberMill lumberMill = new LumberMill(ownerId);
        StoneMine stoneMine = new StoneMine(ownerId);
        assertTrue(firstFarm.placeOn(grid[0][0]));
        assertTrue(secondFarm.placeOn(grid[0][1]));
        assertTrue(lumberMill.placeOn(grid[1][2]));
        assertTrue(stoneMine.placeOn(grid[1][1]));
        AdjacencyBonusCalculator calculator = new AdjacencyBonusCalculator();

        Map<ResourceType, Integer> bonuses = calculator.calculate(map, ownerId);
        assertEquals(1, bonuses.get(ResourceType.FOOD));
        assertEquals(2, bonuses.get(ResourceType.WOOD));
        assertEquals(1, bonuses.get(ResourceType.STONE));

        secondFarm.destroy();
        assertFalse(calculator.calculate(map, ownerId).containsKey(ResourceType.FOOD));
    }

    @Test
    void dockHarvestsOnlyNearbySeaFoodWithStationedWorkers() {
        OwnerId ownerId = OwnerId.create();
        Hex[][] grid = grid(3, 3, TerrainType.PLAINS);
        Hex coast = grid[1][1];
        coast.setTerrainType(TerrainType.COAST);
        Hex fish = grid[1][2];
        fish.setTerrainType(TerrainType.SEA);
        fish.setResourceType(ResourceType.FOOD);
        fish.setResourceCapacity(5);
        GameMap map = new GameMap(grid);
        Dock dock = new Dock(ownerId);
        assertTrue(dock.placeOn(coast));
        assertEquals(0, dock.produceResources(map));
        Worker worker = new Worker(ownerId, coast);
        assertTrue(dock.stationWorker(worker, 1));

        assertEquals(2, dock.produceResources(map));
        assertEquals(3, fish.getResourceCapacity());
        assertTrue(model.buildings.BuildingType.DOCK.canBuildOn(
                coast, new model.technology.TechnologyManager(), TownHallLevel.SETTLEMENT));
        assertFalse(model.buildings.BuildingType.DOCK.canBuildOn(
                grid[0][0], new model.technology.TechnologyManager(), TownHallLevel.SETTLEMENT));
        assertEquals(2, Monument.HAPPINESS_PER_TURN);
    }

    @Test
    void savePreservesTerrainRiversRoadsWallsAndObjectLinks(@TempDir Path tempDirectory) {
        InfrastructureFixture fixture = infrastructureFixture();
        InfrastructureController controller = new InfrastructureController(fixture.state());
        Builder roadBuilder = new Builder(fixture.ownerId(), fixture.roadHex());
        Builder wallBuilder = new Builder(fixture.ownerId(), fixture.wallOrigin());
        fixture.state().addUnit(roadBuilder);
        fixture.state().addUnit(wallBuilder);
        assertTrue(controller.buildRoad(roadBuilder));
        assertTrue(controller.buildWall(wallBuilder, fixture.wallTarget()));
        HexEdge originalEdge = fixture.state().getGameMap()
                .getEdge(fixture.wallOrigin(), fixture.wallTarget()).orElseThrow();
        originalEdge.setRiver(true);
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("stage7.dat"));

        assertTrue(saveManager.save(fixture.state()));
        GameState loaded = saveManager.load().orElseThrow();
        Hex loadedRoadHex = loaded.getGameMap().getHex(fixture.roadHex().getRow(), fixture.roadHex().getCol());
        Hex loadedWallOrigin = loaded.getGameMap().getHex(fixture.wallOrigin().getRow(), fixture.wallOrigin().getCol());
        Hex loadedWallTarget = loaded.getGameMap().getHex(fixture.wallTarget().getRow(), fixture.wallTarget().getCol());
        HexEdge loadedEdge = loaded.getGameMap().getEdge(loadedWallOrigin, loadedWallTarget).orElseThrow();

        assertTrue(loadedRoadHex.hasRoad());
        assertSame(loadedRoadHex, loadedRoadHex.getRoad().orElseThrow().getCurrentHex());
        assertTrue(loadedEdge.hasRiver());
        assertNotNull(loadedEdge.getWall().orElseThrow());
        assertSame(loadedEdge, loadedEdge.getWall().orElseThrow().getCurrentEdge());
    }

    private static InfrastructureFixture infrastructureFixture() {
        OwnerId ownerId = OwnerId.create();
        Hex[][] grid = grid(2, 3, TerrainType.PLAINS);
        discover(grid[0][0], grid[0][1], grid[0][2], grid[1][0], grid[1][1], grid[1][2]);
        grid[0][0].setInsideBorder(true);
        grid[0][1].setInsideBorder(true);
        grid[1][1].setInsideBorder(true);
        GameMap map = new GameMap(grid);
        TownHall townHall = new TownHall(ownerId, 1_000, 10);
        assertTrue(townHall.placeOn(grid[0][0]));
        townHall.getTreasury().addResource(ResourceType.WOOD, 100);
        townHall.getTreasury().addResource(ResourceType.STONE, 100);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(72L), townHall, List.of());
        return new InfrastructureFixture(state, ownerId, townHall, grid[0][1], grid[1][1], grid[1][2]);
    }

    private static Hex[][] grid(int height, int width, TerrainType terrainType) {
        Hex[][] grid = new Hex[height][width];
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                grid[row][column] = hex(row, column, terrainType, null);
            }
        }
        return grid;
    }

    private static Hex hex(int row, int column, TerrainType terrainType, ResourceType resourceType) {
        return new Hex(row, column, 500, terrainType, resourceType);
    }

    private static void discover(Hex... hexes) {
        for (Hex hex : hexes) hex.setDiscovered(true);
    }

    private record InfrastructureFixture(GameState state, OwnerId ownerId, TownHall townHall,
                                         Hex roadHex, Hex wallOrigin, Hex wallTarget) {
    }
}
