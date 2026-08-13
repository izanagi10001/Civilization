package support;

import controller.GameInitializer;
import controller.TurnController;
import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.turn.TurnContext;
import controller.turn.TurnEventBus;
import controller.turn.TurnPhase;
import controller.turn.TurnPhaseExecutionException;
import controller.turn.TurnSubscription;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.Farm;
import model.buildings.StoneMine;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.entity.OwnerId;
import model.game.GameState;
import model.generator.MapGenerationSettings;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.resources.Inventory;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.random.DeterministicRandom;
import model.production.ProductionCommandStatus;
import model.production.ProductionCommandType;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.Explorer;
import model.units.UnitType;
import model.units.Worker;
import util.GameSaveManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class BaselineRegressionHarness {
    private BaselineRegressionHarness() {
    }

    public static void main(String[] args) throws Exception {
        treasuryTransactionsAreAtomic();
        invalidInventoryMutationsAreRejected();
        constructingBuildingChargesResources();
        endTurnCollectsYieldAndPaysUpkeep();
        exactFoodPaymentAvoidsStarvation();
        turnPhasesRunOnceInDocumentedOrder();
        turnEventListenersUseStablePriorityAndCanUnsubscribe();
        failedTurnPhaseStopsLaterPhasesAndPreventsAdvanceAndAutosave();
        playerTurnSystemsDoNotConsumeOrProduceForForeignEntities();
        movementUsesWholePathCost();
        insufficientResourcesRejectCommandWithoutMutation();
        oneTownHallQueueRejectsConcurrentCommandTypes();
        cancellationDoesNotRefundResourcesAndReleasesTheQueue();
        technologyResearchCompletesAfterItsExactTurnCost();
        steelToolsAppliesFlooredMineEfficiency();
        townHallUpgradeAppliesLevelBenefitsAfterCompletion();
        defensiveArchitectureAppliesItsPermanentTownHallBenefits();
        blockedUnitCompletionRemainsActiveForRetry();
        identityIsUniqueAndOwnershipPropagates();
        producedUnitInheritsTheTownHallOwner();
        buildingRejectsAWorkerOwnedByAnotherFaction();
        identicalSeedsGenerateIdenticalMapsAndRandomStates();
        defaultMapUsesExpandedStandardDimensions();
        customMapSettingsDriveDimensionsAndFeatureScaling();
        sameOwnerUnitsShareAHexAndRejectForeignUnits();
        movementTransfersOnlyTheSelectedUnitBetweenStacks();
        removingAUnitDetachesOnlyThatUnitFromItsStack();
        mapCreatesOneSymmetricEdgeForEachAdjacentPair();
        riverAndRoadConnectionChangeMovementCost();
        wallProtectsOnlyItsConfiguredSideAndDetachesWhenDestroyed();
        savePreservesRoadRiverWallAndMapObjectLinks();
        savePreservesUnitStacksAndHexLinks();
        savePreservesAnActiveProductionCommand();
        System.out.println("BASELINE_REGRESSION_OK: 33 scenarios passed");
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
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.GRASSLAND, ResourceType.FOOD);
        hex.setInsideBorder(true);
        Builder builder = new Builder(ownerId, hex);
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);

        require(new BuilderController().constructBuilding(
                builder, BuildingType.FARM, treasury, new TechnologyManager(), 1));
        require(hex.getBuilding() instanceof Farm);
        require(treasury.getAmount(ResourceType.WOOD) == 10);
        require(builder.getCharges() == 2);
        require(builder.getActionPoints() == 1);
        require(hex.getBuilding().isOwnedBy(ownerId));
    }

    private static void endTurnCollectsYieldAndPaysUpkeep() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex farmHex = hex(0, 1, TerrainType.GRASSLAND, ResourceType.FOOD);
        GameMap map = new GameMap(new Hex[][]{{townHex, farmHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(townHex));
        Farm farm = new Farm(ownerId);
        require(farm.placeOn(farmHex));
        Worker worker = new Worker(ownerId, farmHex);
        require(new WorkerController().stationWorker(worker, 1));
        townHall.getTreasury().addResource(ResourceType.WOOD, 50);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(1L), townHall, List.of(worker));

        new TurnController(state).endTurn();

        require(townHall.getTreasury().getAmount(ResourceType.FOOD) == 3);
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 50);
        require(farm.getLastTurnYield() == 3);
        require(worker.getActionPoints() == 0);
    }

    private static void exactFoodPaymentAvoidsStarvation() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(townHex));
        Explorer explorer = new Explorer(ownerId, unitHex);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(1L), townHall, List.of(explorer));

        new TurnController(state).endTurn();

        require(explorer.getActionPoints() == explorer.getMaxActionPoints());
        require(townHall.getTreasury().getAmount(ResourceType.FOOD) == 0);
    }

    private static void turnPhasesRunOnceInDocumentedOrder() {
        GameState state = new GameInitializer().setupNewGame(21L);
        TurnController controller = new TurnController(state);
        List<TurnPhase> observedPhases = new ArrayList<>();

        for (TurnPhase phase : TurnPhase.values()) {
            controller.getEventBus().subscribe(phase, 1_000, context -> {
                require(context.state() == state);
                require(context.endingTurn() == 1);
                require(context.upcomingTurn() == 2);
                observedPhases.add(phase);
            });
        }

        controller.endTurn();
        require(observedPhases.equals(List.of(TurnPhase.values())));
        require(state.getCurrentTurn() == 2);
    }

    private static void turnEventListenersUseStablePriorityAndCanUnsubscribe() {
        GameState state = new GameInitializer().setupNewGame(22L);
        TurnContext context = new TurnContext(state, state.getCurrentTurn());
        TurnEventBus eventBus = new TurnEventBus();
        List<String> calls = new ArrayList<>();

        eventBus.subscribe(TurnPhase.PROCESS_TRIBES, 10, ignored -> calls.add("last"));
        TurnSubscription removable = eventBus.subscribe(
                TurnPhase.PROCESS_TRIBES, 0, ignored -> calls.add("middle-first"));
        eventBus.subscribe(TurnPhase.PROCESS_TRIBES, 0, ignored -> calls.add("middle-second"));
        eventBus.subscribe(TurnPhase.PROCESS_TRIBES, -10, ignored -> calls.add("first"));

        eventBus.publish(TurnPhase.PROCESS_TRIBES, context);
        require(calls.equals(List.of("first", "middle-first", "middle-second", "last")));

        removable.unsubscribe();
        calls.clear();
        eventBus.publish(TurnPhase.PROCESS_TRIBES, context);
        require(calls.equals(List.of("first", "middle-second", "last")));
    }

    private static void failedTurnPhaseStopsLaterPhasesAndPreventsAdvanceAndAutosave() {
        GameState state = new GameInitializer().setupNewGame(23L);
        TurnController controller = new TurnController(state);
        AtomicBoolean autosaveReached = new AtomicBoolean();
        controller.getEventBus().subscribe(TurnPhase.UPDATE_HAPPINESS,
                context -> {
                    throw new IllegalStateException("Happiness failure");
                });
        controller.getEventBus().subscribe(TurnPhase.AUTOSAVE,
                context -> autosaveReached.set(true));

        try {
            controller.endTurn();
            throw new AssertionError("Expected TurnPhaseExecutionException");
        } catch (TurnPhaseExecutionException failure) {
            require(failure.getPhase() == TurnPhase.UPDATE_HAPPINESS);
            require(failure.getEndingTurn() == 1);
            require(failure.getCause() instanceof IllegalStateException);
        }

        require(state.getCurrentTurn() == 1);
        require(!autosaveReached.get());
    }

    private static void playerTurnSystemsDoNotConsumeOrProduceForForeignEntities() {
        OwnerId playerId = OwnerId.create();
        OwnerId foreignOwnerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex foreignFarmHex = hex(0, 1, TerrainType.GRASSLAND, ResourceType.FOOD);
        GameMap map = new GameMap(new Hex[][]{{townHex, foreignFarmHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(townHex));
        Farm foreignFarm = new Farm(foreignOwnerId);
        require(foreignFarm.placeOn(foreignFarmHex));
        Worker foreignWorker = new Worker(foreignOwnerId, foreignFarmHex);
        require(new WorkerController().stationWorker(foreignWorker, 1));
        GameState state = new GameState(map, playerId, new DeterministicRandom(24L),
                townHall, List.of(foreignWorker));

        new TurnController(state).endTurn();

        require(townHall.getTreasury().getAmount(ResourceType.FOOD) == 1);
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 1);
        require(foreignFarm.getLastTurnYield() == 0);
        require(foreignWorker.getActionPoints() == 1);
        require(state.getPlayerUnits().isEmpty());
        require(state.getUnitsOwnedBy(foreignOwnerId).equals(List.of(foreignWorker)));
    }

    private static void movementUsesWholePathCost() {
        OwnerId ownerId = OwnerId.create();
        Hex first = hex(0, 0, TerrainType.PLAINS, null);
        Hex middle = hex(0, 1, TerrainType.PLAINS, null);
        Hex last = hex(0, 2, TerrainType.PLAINS, null);
        first.setDiscovered(true);
        middle.setDiscovered(true);
        last.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{first, middle, last}});
        Builder builder = new Builder(ownerId, first);

        require(new MovementController(map).moveUnit(builder, last));
        require(builder.getActionPoints() == 0);
        require(first.getUnits().isEmpty());
        require(last.containsUnit(builder));
    }

    private static void insufficientResourcesRejectCommandWithoutMutation() {
        GameState state = new GameInitializer().setupNewGame(29L);
        TownHall townHall = state.getPlayerTownHall();

        require(!new ProductionController(state).queueTownHallUpgrade(TownHallLevel.SETTLEMENT));
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 50);
        require(townHall.getTreasury().getAmount(ResourceType.STONE) == 20);
        require(townHall.getProductionQueue().canAcceptCommand());
    }

    private static void oneTownHallQueueRejectsConcurrentCommandTypes() {
        GameState state = new GameInitializer().setupNewGame(30L);
        ProductionController controller = new ProductionController(state);

        require(controller.queueUnit(UnitType.WORKER));
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) == 40);
        require(!controller.queueTechnology(TechnologyType.STONE_MINE_TECH));
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD) == 50);
        require(!controller.getTechnologyAvailability(TechnologyType.STONE_MINE_TECH).available());
        require(state.getPlayerTownHall().getProductionQueue().getActiveCommand().orElseThrow().getType()
                == ProductionCommandType.UNIT);
    }

    private static void cancellationDoesNotRefundResourcesAndReleasesTheQueue() {
        GameState state = new GameInitializer().setupNewGame(31L);
        ProductionController controller = new ProductionController(state);

        require(controller.queueUnit(UnitType.WORKER));
        var cancelledCommand = state.getPlayerTownHall().getProductionQueue().getActiveCommand().orElseThrow();
        require(controller.cancelActiveCommand());
        require(cancelledCommand.getStatus() == ProductionCommandStatus.CANCELLED);
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) == 40);
        require(state.getPlayerTownHall().getProductionQueue().canAcceptCommand());
        require(controller.queueUnit(UnitType.BUILDER));
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD) == 35);
    }

    private static void technologyResearchCompletesAfterItsExactTurnCost() {
        GameState state = new GameInitializer().setupNewGame(32L);
        ProductionController controller = new ProductionController(state);

        require(controller.queueTechnology(TechnologyType.STONE_MINE_TECH));
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD) == 30);
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();
        require(!state.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.STONE_MINE_TECH));
        new TurnController(state).endTurn();
        require(state.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.STONE_MINE_TECH));
        require(state.getPlayerTownHall().getProductionQueue().canAcceptCommand());
    }

    private static void townHallUpgradeAppliesLevelBenefitsAfterCompletion() {
        GameState state = new GameInitializer().setupNewGame(33L);
        TownHall townHall = state.getPlayerTownHall();
        ProductionController controller = new ProductionController(state);
        townHall.getTreasury().addResource(ResourceType.STONE, 30);
        require(townHall.applyDamage(60) == 50);

        require(controller.queueTownHallUpgrade(TownHallLevel.SETTLEMENT));
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 0);
        require(townHall.getTreasury().getAmount(ResourceType.STONE) == 0);
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();
        require(townHall.getLevel() == TownHallLevel.BASE_CAMP);
        new TurnController(state).endTurn();

        require(townHall.getLevel() == TownHallLevel.SETTLEMENT);
        require(townHall.getTreasury().getInventory(ResourceType.FOOD).getMaxCapacity() == 200);
        require(townHall.getBaseUnitCap() == 15);
        require(townHall.getHealth() == 200);
    }

    private static void steelToolsAppliesFlooredMineEfficiency() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex mineHex = hex(0, 1, TerrainType.PLAINS, ResourceType.STONE);
        GameMap map = new GameMap(new Hex[][]{{townHex, mineHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(townHex));
        townHall.getTechnologyManager().unlockTechnology(TechnologyType.STEEL_TOOLS);
        townHall.getTreasury().addResource(ResourceType.WOOD, 10);
        StoneMine mine = new StoneMine(ownerId);
        require(mine.placeOn(mineHex));
        Worker worker = new Worker(ownerId, mineHex);
        require(mine.stationWorker(worker, 1));
        GameState state = new GameState(map, ownerId, new DeterministicRandom(36L), townHall, List.of(worker));

        new TurnController(state).endTurn();

        require(mine.getLastTurnYield() == 3);
        require(townHall.getTreasury().getAmount(ResourceType.STONE) == 3);
        require(mineHex.getResourceCapacity() == 497);
    }

    private static void blockedUnitCompletionRemainsActiveForRetry() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(townHex));
        townHall.getTreasury().addResource(ResourceType.FOOD, 20);
        GameState state = new GameState(new GameMap(new Hex[][]{{townHex}}), ownerId,
                new DeterministicRandom(34L), townHall, List.of());

        require(new ProductionController(state).queueUnit(UnitType.WORKER));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();

        var command = townHall.getProductionQueue().getActiveCommand().orElseThrow();
        require(command.getTurnsRemaining() == 0);
        require(command.getStatus() == ProductionCommandStatus.ACTIVE);
    }

    private static void defensiveArchitectureAppliesItsPermanentTownHallBenefits() {
        GameState state = new GameInitializer().setupNewGame(35L);
        TownHall townHall = state.getPlayerTownHall();
        require(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        require(townHall.upgradeTo(TownHallLevel.CAPITAL));
        townHall.getTreasury().addResource(ResourceType.STONE, 100);

        require(new ProductionController(state).queueTechnology(TechnologyType.DEFENSIVE_ARCHITECTURE));
        for (int turn = 0; turn < TechnologyType.DEFENSIVE_ARCHITECTURE.getRequiredTurns(); turn++) {
            new TurnController(state).endTurn();
        }

        require(townHall.getTechnologyManager().isUnlocked(TechnologyType.DEFENSIVE_ARCHITECTURE));
        require(townHall.getMaxHealth() == 350);
        require(townHall.getDefense() == 30);
        require(state.getGameMap().getEdges().stream()
                .filter(edge -> edge.contains(townHall.getCurrentHex()))
                .allMatch(edge -> edge.getWall().filter(wall -> wall.protects(
                        townHall.getCurrentHex(), townHall.getOwnerId())).isPresent()));
    }

    private static void savePreservesAnActiveProductionCommand() throws Exception {
        GameState state = new GameInitializer().setupNewGame();
        var playerId = state.getPlayerId();
        var townHallId = state.getPlayerTownHall().getId();
        var unitIds = state.getActiveUnits().stream().map(unit -> unit.getId()).toList();
        require(new ProductionController(state).queueUnit(UnitType.WORKER));
        Path saveFile = Files.createTempFile("civilization6-baseline-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(state));
            GameState loaded = saveManager.load().orElseThrow();
            require(loaded.getPlayerTownHall().getProductionQueue().getActiveCommand().isPresent());
            var loadedCommand = loaded.getPlayerTownHall().getProductionQueue().getActiveCommand().orElseThrow();
            require(UnitType.WORKER.getDisplayName().equals(loadedCommand.getName()));
            require(loadedCommand.getType() == ProductionCommandType.UNIT);
            require(loadedCommand.getStatus() == ProductionCommandStatus.ACTIVE);
            require(loadedCommand.getTurnsRemaining() == UnitType.WORKER.getRequiredTurns());
            require(playerId.equals(loaded.getPlayerId()));
            require(townHallId.equals(loaded.getPlayerTownHall().getId()));
            require(unitIds.equals(loaded.getActiveUnits().stream().map(unit -> unit.getId()).toList()));
            require(loaded.findUnit(unitIds.get(0)).isPresent());
            for (int index = 0; index < 32; index++) {
                require(state.getRandomSource().nextInt(10_000) == loaded.getRandomSource().nextInt(10_000));
            }
        } finally {
            Files.deleteIfExists(saveFile);
        }
    }

    private static void identityIsUniqueAndOwnershipPropagates() {
        OwnerId ownerId = OwnerId.create();
        Builder first = new Builder(ownerId, null);
        Builder second = new Builder(ownerId, null);

        require(!first.getId().equals(second.getId()));
        require(first.isOwnedBy(ownerId));
        require(second.isOwnedBy(ownerId));
    }

    private static void producedUnitInheritsTheTownHallOwner() {
        GameState state = new GameInitializer().setupNewGame();
        int initialUnitCount = state.getActiveUnits().size();

        require(new ProductionController(state).queueUnit(UnitType.WORKER));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();

        require(state.getActiveUnits().size() == initialUnitCount + 1);
        require(state.getActiveUnits().stream().allMatch(state::isPlayerOwned));
    }

    private static void buildingRejectsAWorkerOwnedByAnotherFaction() {
        OwnerId buildingOwner = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.GRASSLAND, ResourceType.FOOD);
        Farm farm = new Farm(buildingOwner);
        Worker foreignWorker = new Worker(OwnerId.create(), hex);

        require(farm.placeOn(hex));
        require(!farm.stationWorker(foreignWorker, 1));
    }

    private static void identicalSeedsGenerateIdenticalMapsAndRandomStates() {
        long seed = 2026_08_13L;
        GameState first = new GameInitializer().setupNewGame(seed);
        GameState second = new GameInitializer().setupNewGame(seed);

        require(first.getSeed() == seed);
        require(mapFingerprint(first.getGameMap()).equals(mapFingerprint(second.getGameMap())));
        require(first.getRandomSource().getState() == second.getRandomSource().getState());
    }

    private static void defaultMapUsesExpandedStandardDimensions() {
        GameState state = new GameInitializer().setupNewGame(37L);

        require(state.getGameMap().getWidth() == 32);
        require(state.getGameMap().getHeight() == 32);
        require(state.getGameMap().getAllHexes().size() == 1_024);
    }

    private static void customMapSettingsDriveDimensionsAndFeatureScaling() {
        MapGenerationSettings settings = new MapGenerationSettings(24, 30);
        GameState state = new GameInitializer(() -> 38L, settings).setupNewGame();

        require(state.getGameMap().getWidth() == 24);
        require(state.getGameMap().getHeight() == 30);
        require(settings.area() == 720);
        require(settings.scaleFeatureCount(4) == 7);
        require(settings.scaleFeatureCount(3) == 5);
        requireThrows(() -> new MapGenerationSettings(11, 32));
        requireThrows(() -> new MapGenerationSettings(32, 65));
    }

    private static void sameOwnerUnitsShareAHexAndRejectForeignUnits() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);
        Builder builder = new Builder(ownerId, hex);
        Worker worker = new Worker(ownerId, hex);
        Explorer foreignExplorer = new Explorer(OwnerId.create(), null);

        require(hex.getUnitCount() == 2);
        require(hex.containsUnit(builder));
        require(hex.containsUnit(worker));
        require(!foreignExplorer.placeAt(hex));
    }

    private static void movementTransfersOnlyTheSelectedUnitBetweenStacks() {
        OwnerId ownerId = OwnerId.create();
        Hex origin = hex(0, 0, TerrainType.PLAINS, null);
        Hex destination = hex(0, 1, TerrainType.PLAINS, null);
        origin.setDiscovered(true);
        destination.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{origin, destination}});
        Builder movingBuilder = new Builder(ownerId, origin);
        Explorer remainingExplorer = new Explorer(ownerId, origin);
        Worker destinationWorker = new Worker(ownerId, destination);

        require(new MovementController(map).moveUnit(movingBuilder, destination));
        require(origin.getUnits().equals(List.of(remainingExplorer)));
        require(destination.containsUnit(destinationWorker));
        require(destination.containsUnit(movingBuilder));
        require(destination.getUnitCount() == 2);
    }

    private static void removingAUnitDetachesOnlyThatUnitFromItsStack() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{hex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(hex));
        Builder removedBuilder = new Builder(ownerId, hex);
        Worker remainingWorker = new Worker(ownerId, hex);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(3L),
                townHall, List.of(removedBuilder, remainingWorker));

        require(state.removeUnit(removedBuilder));
        require(!removedBuilder.isAlive());
        require(removedBuilder.getCurrentHex() == null);
        require(!hex.containsUnit(removedBuilder));
        require(hex.containsUnit(remainingWorker));
        require(state.getActiveUnits().equals(List.of(remainingWorker)));
    }

    private static void mapCreatesOneSymmetricEdgeForEachAdjacentPair() {
        Hex first = hex(0, 0, TerrainType.PLAINS, null);
        Hex second = hex(0, 1, TerrainType.PLAINS, null);
        Hex third = hex(0, 2, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{first, second, third}});
        HexEdge forward = map.getEdge(first, second).orElseThrow();
        HexEdge reverse = map.getEdge(second, first).orElseThrow();

        require(forward == reverse);
        require(map.getEdges().size() == 2);
        require(map.getEdge(first, third).isEmpty());
        requireThrows(() -> new GameMap(new Hex[][]{{hex(1, 0, TerrainType.PLAINS, null)}}));
    }

    private static void riverAndRoadConnectionChangeMovementCost() {
        OwnerId ownerId = OwnerId.create();
        Hex plains = hex(0, 0, TerrainType.PLAINS, null);
        Hex forest = hex(0, 1, TerrainType.FOREST, null);
        plains.setDiscovered(true);
        forest.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{plains, forest}});
        HexEdge edge = map.getEdge(plains, forest).orElseThrow();
        edge.setRiver(true);
        Explorer explorer = new Explorer(ownerId, plains);

        require(map.getMovementCost(plains, forest) == 3);
        require(new MovementController(map).moveUnit(explorer, forest));
        require(explorer.getActionPoints() == 1);

        Road plainsRoad = new Road(ownerId);
        Road forestRoad = new Road(ownerId);
        require(plainsRoad.placeOn(plains));
        require(map.getMovementCost(plains, forest) == 3);
        require(forestRoad.placeOn(forest));
        require(map.getMovementCost(plains, forest) == 1);
    }

    private static void wallProtectsOnlyItsConfiguredSideAndDetachesWhenDestroyed() {
        OwnerId ownerId = OwnerId.create();
        Hex outside = hex(0, 0, TerrainType.PLAINS, null);
        Hex defended = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{outside, defended}});
        HexEdge edge = map.getEdge(outside, defended).orElseThrow();
        Wall wall = new Wall(ownerId, 60);

        require(edge.placeWall(wall, defended));
        require(edge.getDefenseBonus(defended, ownerId) == Wall.DEFENSE_BONUS);
        require(edge.getDefenseBonus(outside, ownerId) == 0);
        require(edge.getDefenseBonus(defended, OwnerId.create()) == 0);
        wall.applyDamage(60);
        require(!wall.isActive());
        require(wall.getCurrentEdge() == null);
        require(edge.getWall().isEmpty());
    }

    private static void savePreservesRoadRiverWallAndMapObjectLinks() throws Exception {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.FOREST, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(townHex));
        Builder builder = new Builder(ownerId, unitHex);
        Road townRoad = new Road(ownerId);
        Road unitRoad = new Road(ownerId);
        require(townRoad.placeOn(townHex));
        require(unitRoad.placeOn(unitHex));
        HexEdge edge = map.getEdge(townHex, unitHex).orElseThrow();
        edge.setRiver(true);
        Wall wall = new Wall(ownerId);
        require(edge.placeWall(wall, townHex));
        GameState state = new GameState(map, ownerId, new DeterministicRandom(12L),
                townHall, List.of(builder));
        Path saveFile = Files.createTempFile("civilization6-edge-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(state));
            GameState loaded = saveManager.load().orElseThrow();
            Hex loadedTownHex = loaded.getGameMap().getHex(0, 0);
            Hex loadedUnitHex = loaded.getGameMap().getHex(0, 1);
            HexEdge loadedEdge = loaded.getGameMap().getEdge(loadedTownHex, loadedUnitHex).orElseThrow();
            Wall loadedWall = loadedEdge.getWall().orElseThrow();

            require(loadedEdge == loaded.getGameMap().getEdge(loadedUnitHex, loadedTownHex).orElseThrow());
            require(loadedEdge.hasRiver());
            require(townRoad.getId().equals(loadedTownHex.getRoad().orElseThrow().getId()));
            require(unitRoad.getId().equals(loadedUnitHex.getRoad().orElseThrow().getId()));
            require(loadedTownHex == loadedTownHex.getRoad().orElseThrow().getCurrentHex());
            require(wall.getId().equals(loadedWall.getId()));
            require(loadedEdge == loadedWall.getCurrentEdge());
            require(loadedTownHex == loadedWall.getProtectedHex());
        } finally {
            Files.deleteIfExists(saveFile);
        }
    }

    private static void savePreservesUnitStacksAndHexLinks() throws Exception {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{hex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(hex));
        Builder builder = new Builder(ownerId, hex);
        Worker worker = new Worker(ownerId, hex);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(9L),
                townHall, List.of(builder, worker));
        Path saveFile = Files.createTempFile("civilization6-stack-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(state));
            GameState loaded = saveManager.load().orElseThrow();
            Hex loadedHex = loaded.getGameMap().getHex(0, 0);
            require(loadedHex.getUnitCount() == 2);
            for (model.units.Unit loadedUnit : loadedHex.getUnits()) {
                require(loadedUnit.getCurrentHex() == loadedHex);
                require(loaded.findUnit(loadedUnit.getId()).isPresent());
            }
        } finally {
            Files.deleteIfExists(saveFile);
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
