package support;

import controller.GameInitializer;
import controller.TurnController;
import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.Farm;
import model.buildings.TownHall;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.Inventory;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyManager;
import model.units.Builder;
import model.units.Explorer;
import model.units.UnitType;
import model.units.Worker;
import util.GameSaveManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class BaselineRegressionHarness {
    private BaselineRegressionHarness() {
    }

    public static void main(String[] args) throws Exception {
        treasuryTransactionsAreAtomic();
        invalidInventoryMutationsAreRejected();
        constructingBuildingChargesResources();
        endTurnCollectsYieldAndPaysUpkeep();
        exactFoodPaymentAvoidsStarvation();
        movementUsesWholePathCost();
        savePreservesAnActiveProductionTask();
        System.out.println("BASELINE_REGRESSION_OK: 7 scenarios passed");
    }

    private static void treasuryTransactionsAreAtomic() {
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);
        treasury.addResource(ResourceType.STONE, 5);

        require(!treasury.spend(Map.of(ResourceType.WOOD, 10, ResourceType.STONE, 10)));
        require(treasury.getAmount(ResourceType.WOOD) == 20);
        require(treasury.getAmount(ResourceType.STONE) == 5);
    }

    private static void invalidInventoryMutationsAreRejected() {
        Inventory inventory = new Inventory(ResourceType.FOOD, 100);
        requireThrows(() -> inventory.add(-1));
        requireThrows(() -> inventory.consume(-1));
        requireThrows(() -> inventory.setMaxCapacity(-1));
    }

    private static void constructingBuildingChargesResources() {
        Hex hex = hex(0, 0, TerrainType.GRASSLAND, ResourceType.FOOD);
        hex.setInsideBorder(true);
        Builder builder = new Builder(hex);
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);

        require(new BuilderController().constructBuilding(
                builder, BuildingType.FARM, treasury, new TechnologyManager(), 1));
        require(hex.getBuilding() instanceof Farm);
        require(treasury.getAmount(ResourceType.WOOD) == 10);
        require(builder.getCharges() == 2);
        require(builder.getActionPoints() == 1);
    }

    private static void endTurnCollectsYieldAndPaysUpkeep() {
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex farmHex = hex(0, 1, TerrainType.GRASSLAND, ResourceType.FOOD);
        GameMap map = new GameMap(new Hex[][]{{townHex, farmHex}});
        TownHall townHall = new TownHall(100, 10);
        require(townHall.placeOn(townHex));
        Farm farm = new Farm();
        require(farm.placeOn(farmHex));
        Worker worker = new Worker(farmHex);
        require(new WorkerController().stationWorker(worker, 1));
        townHall.getTreasury().addResource(ResourceType.WOOD, 50);
        GameState state = new GameState(map, townHall, List.of(worker));

        new TurnController(state).endTurn();

        require(townHall.getTreasury().getAmount(ResourceType.FOOD) == 3);
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 50);
        require(farm.getLastTurnYield() == 3);
        require(worker.getActionPoints() == 0);
    }

    private static void exactFoodPaymentAvoidsStarvation() {
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(100, 10);
        require(townHall.placeOn(townHex));
        Explorer explorer = new Explorer(unitHex);
        GameState state = new GameState(map, townHall, List.of(explorer));

        new TurnController(state).endTurn();

        require(explorer.getActionPoints() == explorer.getMaxActionPoints());
        require(townHall.getTreasury().getAmount(ResourceType.FOOD) == 0);
    }

    private static void movementUsesWholePathCost() {
        Hex first = hex(0, 0, TerrainType.PLAINS, null);
        Hex middle = hex(0, 1, TerrainType.PLAINS, null);
        Hex last = hex(0, 2, TerrainType.PLAINS, null);
        first.setDiscovered(true);
        middle.setDiscovered(true);
        last.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{first, middle, last}});
        Builder builder = new Builder(first);

        require(new MovementController(map).moveUnit(builder, last));
        require(builder.getActionPoints() == 0);
        require(first.getUnit() == null);
        require(last.getUnit() == builder);
    }

    private static void savePreservesAnActiveProductionTask() throws Exception {
        GameState state = new GameInitializer().setupNewGame();
        require(new ProductionController(state).queueUnit(UnitType.WORKER));
        Path saveFile = Files.createTempFile("civilization6-baseline-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(state));
            GameState loaded = saveManager.load().orElseThrow();
            require(loaded.getPlayerTownHall().getUnitQueue().getCurrentTask() != null);
            require(UnitType.WORKER.name().equals(
                    loaded.getPlayerTownHall().getUnitQueue().getCurrentTask().getName()));
        } finally {
            Files.deleteIfExists(saveFile);
        }
    }

    private static Hex hex(int row, int column, TerrainType terrain, ResourceType resource) {
        return new Hex(row, column, 500, terrain, resource);
    }

    private static void require(boolean condition) {
        if (!condition) throw new AssertionError("Baseline regression failed");
    }

    private static void requireThrows(Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
        }
    }
}
