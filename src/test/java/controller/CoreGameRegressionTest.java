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
import model.map.TerrainType;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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
        assertNull(first.getUnit());
        assertSame(builder, last.getUnit());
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
