package controller;

import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.Farm;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.random.DeterministicRandom;
import model.technology.TechnologyManager;
import model.units.Builder;
import model.units.Explorer;
import model.units.UnitType;
import model.units.Worker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreGameRegressionTest {
    @Test
    void constructingBuildingIsAtomicAndChargesResources() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.GRASSLAND, ResourceType.FOOD);
        hex.setInsideBorder(true);
        Builder builder = new Builder(ownerId, hex);
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);

        boolean built = new BuilderController().constructBuilding(
                builder, BuildingType.FARM, treasury, new TechnologyManager(), 1);

        assertTrue(built);
        assertInstanceOf(Farm.class, hex.getBuilding());
        assertEquals(10, treasury.getAmount(ResourceType.WOOD));
        assertEquals(2, builder.getCharges());
        assertEquals(1, builder.getActionPoints());
        assertEquals(ownerId, hex.getBuilding().getOwnerId());
    }

    @Test
    void endTurnCollectsBuildingYieldAndPaysUpkeep() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex farmHex = hex(0, 1, TerrainType.GRASSLAND, ResourceType.FOOD);
        GameMap map = new GameMap(new Hex[][]{{townHex, farmHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Farm farm = new Farm(ownerId);
        assertTrue(farm.placeOn(farmHex));
        Worker worker = new Worker(ownerId, farmHex);
        assertTrue(new WorkerController().stationWorker(worker, 1));
        townHall.getTreasury().addResource(ResourceType.WOOD, 50);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(1L), townHall, List.of(worker));

        new TurnController(state).endTurn();

        assertEquals(3, townHall.getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(50, townHall.getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(3, farm.getLastTurnYield());
        assertEquals(0, worker.getActionPoints());
    }

    @Test
    void exactFoodPaymentDoesNotApplyStarvationPenalty() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Explorer explorer = new Explorer(ownerId, unitHex);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(1L), townHall, List.of(explorer));

        new TurnController(state).endTurn();

        assertEquals(explorer.getMaxActionPoints(), explorer.getActionPoints());
        assertEquals(0, townHall.getTreasury().getAmount(ResourceType.FOOD));
    }

    @Test
    void movementUsesWholePathCostAndConsistentNeighbors() {
        OwnerId ownerId = OwnerId.create();
        Hex first = hex(0, 0, TerrainType.PLAINS, null);
        Hex middle = hex(0, 1, TerrainType.PLAINS, null);
        Hex last = hex(0, 2, TerrainType.PLAINS, null);
        first.setDiscovered(true);
        middle.setDiscovered(true);
        last.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{first, middle, last}});
        Builder builder = new Builder(ownerId, first);

        assertTrue(new MovementController(map).moveUnit(builder, last));
        assertEquals(0, builder.getActionPoints());
        assertTrue(first.getUnits().isEmpty());
        assertTrue(last.containsUnit(builder));
    }

    @Test
    void saveWorksWhileProductionQueueIsNotEmpty(@TempDir Path tempDirectory) {
        GameState state = new GameInitializer().setupNewGame();
        var townHallId = state.getPlayerTownHall().getId();
        var unitIds = state.getActiveUnits().stream().map(unit -> unit.getId()).toList();
        assertTrue(new ProductionController(state).queueUnit(UnitType.WORKER));
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("save.dat"));

        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();

        assertNotNull(loaded.getPlayerTownHall().getUnitQueue().getCurrentTask());
        assertEquals(UnitType.WORKER.name(), loaded.getPlayerTownHall().getUnitQueue().getCurrentTask().getName());
        assertEquals(state.getPlayerId(), loaded.getPlayerId());
        assertEquals(townHallId, loaded.getPlayerTownHall().getId());
        assertEquals(unitIds, loaded.getActiveUnits().stream().map(unit -> unit.getId()).toList());
        assertEquals(unitIds.get(0), loaded.findUnit(unitIds.get(0)).orElseThrow().getId());
        for (int index = 0; index < 32; index++) {
            assertEquals(state.getRandomSource().nextInt(10_000), loaded.getRandomSource().nextInt(10_000));
        }
    }

    @Test
    void unitsOfTheSameTypeHaveDifferentIdsAndTheSameOwner() {
        OwnerId ownerId = OwnerId.create();

        Builder first = new Builder(ownerId, null);
        Builder second = new Builder(ownerId, null);

        assertTrue(first.isOwnedBy(ownerId));
        assertTrue(second.isOwnedBy(ownerId));
        org.junit.jupiter.api.Assertions.assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void producedUnitInheritsTheTownHallOwner() {
        GameState state = new GameInitializer().setupNewGame();
        int initialUnitCount = state.getActiveUnits().size();

        assertTrue(new ProductionController(state).queueUnit(UnitType.WORKER));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();

        assertEquals(initialUnitCount + 1, state.getActiveUnits().size());
        assertTrue(state.getActiveUnits().stream().allMatch(state::isPlayerOwned));
    }

    @Test
    void buildingRejectsAWorkerOwnedByAnotherFaction() {
        OwnerId buildingOwner = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.GRASSLAND, ResourceType.FOOD);
        Farm farm = new Farm(buildingOwner);
        Worker foreignWorker = new Worker(OwnerId.create(), hex);

        assertTrue(farm.placeOn(hex));
        org.junit.jupiter.api.Assertions.assertFalse(farm.stationWorker(foreignWorker, 1));
    }

    @Test
    void identicalSeedsGenerateIdenticalMapsAndRandomStates() {
        long seed = 2026_08_13L;

        GameState first = new GameInitializer().setupNewGame(seed);
        GameState second = new GameInitializer().setupNewGame(seed);

        assertEquals(seed, first.getSeed());
        assertEquals(mapFingerprint(first.getGameMap()), mapFingerprint(second.getGameMap()));
        assertEquals(first.getRandomSource().getState(), second.getRandomSource().getState());
    }

    @Test
    void sameOwnerUnitsCanShareAHexAndForeignUnitsAreRejected() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);
        Builder builder = new Builder(ownerId, hex);
        Worker worker = new Worker(ownerId, hex);
        Explorer foreignExplorer = new Explorer(OwnerId.create(), null);

        assertEquals(2, hex.getUnitCount());
        assertTrue(hex.containsUnit(builder));
        assertTrue(hex.containsUnit(worker));
        assertFalse(foreignExplorer.placeAt(hex));
    }

    @Test
    void movementTransfersOnlyTheSelectedUnitBetweenStacks() {
        OwnerId ownerId = OwnerId.create();
        Hex origin = hex(0, 0, TerrainType.PLAINS, null);
        Hex destination = hex(0, 1, TerrainType.PLAINS, null);
        origin.setDiscovered(true);
        destination.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{origin, destination}});
        Builder movingBuilder = new Builder(ownerId, origin);
        Explorer remainingExplorer = new Explorer(ownerId, origin);
        Worker destinationWorker = new Worker(ownerId, destination);

        assertTrue(new MovementController(map).moveUnit(movingBuilder, destination));

        assertEquals(List.of(remainingExplorer), origin.getUnits());
        assertTrue(destination.containsUnit(destinationWorker));
        assertTrue(destination.containsUnit(movingBuilder));
        assertEquals(2, destination.getUnitCount());
    }

    @Test
    void removingAUnitDetachesOnlyThatUnitFromItsStack() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{hex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(hex));
        Builder removedBuilder = new Builder(ownerId, hex);
        Worker remainingWorker = new Worker(ownerId, hex);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(3L),
                townHall, List.of(removedBuilder, remainingWorker));

        assertTrue(state.removeUnit(removedBuilder));

        assertFalse(removedBuilder.isAlive());
        assertNull(removedBuilder.getCurrentHex());
        assertFalse(hex.containsUnit(removedBuilder));
        assertTrue(hex.containsUnit(remainingWorker));
        assertEquals(List.of(remainingWorker), state.getActiveUnits());
    }

    @Test
    void mapCreatesOneSymmetricEdgeForEachAdjacentPair() {
        Hex first = hex(0, 0, TerrainType.PLAINS, null);
        Hex second = hex(0, 1, TerrainType.PLAINS, null);
        Hex third = hex(0, 2, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{first, second, third}});

        HexEdge forward = map.getEdge(first, second).orElseThrow();
        HexEdge reverse = map.getEdge(second, first).orElseThrow();

        assertSame(forward, reverse);
        assertEquals(2, map.getEdges().size());
        assertTrue(map.getEdge(first, third).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> new GameMap(new Hex[][]{{hex(1, 0, TerrainType.PLAINS, null)}}));
    }

    @Test
    void riverAndRoadConnectionChangeMovementCost() {
        OwnerId ownerId = OwnerId.create();
        Hex plains = hex(0, 0, TerrainType.PLAINS, null);
        Hex forest = hex(0, 1, TerrainType.FOREST, null);
        plains.setDiscovered(true);
        forest.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{plains, forest}});
        HexEdge edge = map.getEdge(plains, forest).orElseThrow();
        edge.setRiver(true);
        Explorer explorer = new Explorer(ownerId, plains);

        assertEquals(3, map.getMovementCost(plains, forest));
        assertTrue(new MovementController(map).moveUnit(explorer, forest));
        assertEquals(1, explorer.getActionPoints());

        Road plainsRoad = new Road(ownerId);
        Road forestRoad = new Road(ownerId);
        assertTrue(plainsRoad.placeOn(plains));
        assertEquals(3, map.getMovementCost(plains, forest));
        assertTrue(forestRoad.placeOn(forest));
        assertEquals(1, map.getMovementCost(plains, forest));
    }

    @Test
    void wallProtectsOnlyItsConfiguredSideAndDetachesWhenDestroyed() {
        OwnerId ownerId = OwnerId.create();
        Hex outside = hex(0, 0, TerrainType.PLAINS, null);
        Hex defended = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{outside, defended}});
        HexEdge edge = map.getEdge(outside, defended).orElseThrow();
        Wall wall = new Wall(ownerId, 60);

        assertTrue(edge.placeWall(wall, defended));
        assertEquals(Wall.DEFENSE_BONUS, edge.getDefenseBonus(defended, ownerId));
        assertEquals(0, edge.getDefenseBonus(outside, ownerId));
        assertEquals(0, edge.getDefenseBonus(defended, OwnerId.create()));

        wall.applyDamage(60);

        assertFalse(wall.isActive());
        assertNull(wall.getCurrentEdge());
        assertTrue(edge.getWall().isEmpty());
    }

    @Test
    void savePreservesRoadRiverWallAndMapObjectLinks(@TempDir Path tempDirectory) {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.FOREST, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Builder builder = new Builder(ownerId, unitHex);
        Road townRoad = new Road(ownerId);
        Road unitRoad = new Road(ownerId);
        assertTrue(townRoad.placeOn(townHex));
        assertTrue(unitRoad.placeOn(unitHex));
        HexEdge edge = map.getEdge(townHex, unitHex).orElseThrow();
        edge.setRiver(true);
        Wall wall = new Wall(ownerId);
        assertTrue(edge.placeWall(wall, townHex));
        GameState state = new GameState(map, ownerId, new DeterministicRandom(12L),
                townHall, List.of(builder));
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("edge-save.dat"));

        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();
        Hex loadedTownHex = loaded.getGameMap().getHex(0, 0);
        Hex loadedUnitHex = loaded.getGameMap().getHex(0, 1);
        HexEdge loadedEdge = loaded.getGameMap().getEdge(loadedTownHex, loadedUnitHex).orElseThrow();
        Wall loadedWall = loadedEdge.getWall().orElseThrow();

        assertSame(loadedEdge, loaded.getGameMap().getEdge(loadedUnitHex, loadedTownHex).orElseThrow());
        assertTrue(loadedEdge.hasRiver());
        assertEquals(townRoad.getId(), loadedTownHex.getRoad().orElseThrow().getId());
        assertEquals(unitRoad.getId(), loadedUnitHex.getRoad().orElseThrow().getId());
        assertSame(loadedTownHex, loadedTownHex.getRoad().orElseThrow().getCurrentHex());
        assertEquals(wall.getId(), loadedWall.getId());
        assertSame(loadedEdge, loadedWall.getCurrentEdge());
        assertSame(loadedTownHex, loadedWall.getProtectedHex());
    }

    @Test
    void savePreservesUnitStacksAndBidirectionalHexLinks(@TempDir Path tempDirectory) {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{hex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(hex));
        Builder builder = new Builder(ownerId, hex);
        Worker worker = new Worker(ownerId, hex);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(9L),
                townHall, List.of(builder, worker));
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("stack-save.dat"));

        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();
        Hex loadedHex = loaded.getGameMap().getHex(0, 0);

        assertEquals(2, loadedHex.getUnitCount());
        for (model.units.Unit loadedUnit : loadedHex.getUnits()) {
            assertSame(loadedHex, loadedUnit.getCurrentHex());
            assertTrue(loaded.findUnit(loadedUnit.getId()).isPresent());
        }
    }

    private static String mapFingerprint(GameMap gameMap) {
        StringBuilder fingerprint = new StringBuilder();
        for (Hex hex : gameMap.getAllHexes()) {
            fingerprint.append(hex.getTerrainType())
                    .append(':')
                    .append(hex.getResourceType())
                    .append(':')
                    .append(hex.getResourceCapacity())
                    .append('|');
        }
        return fingerprint.toString();
    }

    private static Hex hex(int row, int column, TerrainType terrain, ResourceType resource) {
        return new Hex(row, column, 500, terrain, resource);
    }
}
