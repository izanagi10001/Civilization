package controller;

import controller.movement.MovementController;
import controller.combat.CombatController;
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
import model.buildings.Stable;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.entity.OwnerId;
import model.combat.CombatResolver;
import model.combat.CombatSide;
import model.combat.CombatTargetType;
import model.combat.damage.MilitaryDamageChain;
import model.game.GameState;
import model.generator.MapGenerationSettings;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.random.DeterministicRandom;
import model.production.ProductionCommandStatus;
import model.production.ProductionCommandType;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.Archer;
import model.units.Catapult;
import model.units.Cavalry;
import model.units.Explorer;
import model.units.MilitaryUnitKind;
import model.units.Swordsman;
import model.units.UnitType;
import model.units.Worker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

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
        assertEquals(builder.getMaxActionPoints() - 1, builder.getActionPoints());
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

        assertEquals(4, townHall.getTreasury().getAmount(ResourceType.FOOD));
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
    void turnPhasesRunOnceInDocumentedOrder() {
        GameState state = new GameInitializer().setupNewGame(21L);
        TurnController controller = new TurnController(state);
        List<TurnPhase> observedPhases = new ArrayList<>();

        for (TurnPhase phase : TurnPhase.values()) {
            controller.getEventBus().subscribe(phase, 1_000, context -> {
                assertSame(state, context.state());
                assertEquals(1, context.endingTurn());
                assertEquals(2, context.upcomingTurn());
                observedPhases.add(phase);
            });
        }

        controller.endTurn();

        assertEquals(List.of(TurnPhase.values()), observedPhases);
        assertEquals(2, state.getCurrentTurn());
    }

    @Test
    void turnEventListenersUseStablePriorityAndCanUnsubscribe() {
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
        assertEquals(List.of("first", "middle-first", "middle-second", "last"), calls);

        removable.unsubscribe();
        calls.clear();
        eventBus.publish(TurnPhase.PROCESS_TRIBES, context);
        assertEquals(List.of("first", "middle-second", "last"), calls);
    }

    @Test
    void failedTurnPhaseStopsLaterPhasesAndPreventsAdvanceAndAutosave() {
        GameState state = new GameInitializer().setupNewGame(23L);
        TurnController controller = new TurnController(state);
        AtomicBoolean autosaveReached = new AtomicBoolean();
        controller.getEventBus().subscribe(TurnPhase.UPDATE_HAPPINESS,
                context -> {
                    throw new IllegalStateException("Happiness failure");
                });
        controller.getEventBus().subscribe(TurnPhase.AUTOSAVE,
                context -> autosaveReached.set(true));

        TurnPhaseExecutionException failure = assertThrows(
                TurnPhaseExecutionException.class, controller::endTurn);

        assertEquals(TurnPhase.UPDATE_HAPPINESS, failure.getPhase());
        assertEquals(1, failure.getEndingTurn());
        assertInstanceOf(IllegalStateException.class, failure.getCause());
        assertEquals(1, state.getCurrentTurn());
        assertFalse(autosaveReached.get());
    }

    @Test
    void playerTurnSystemsDoNotConsumeOrProduceForForeignEntities() {
        OwnerId playerId = OwnerId.create();
        OwnerId foreignOwnerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex foreignFarmHex = hex(0, 1, TerrainType.GRASSLAND, ResourceType.FOOD);
        GameMap map = new GameMap(new Hex[][]{{townHex, foreignFarmHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Farm foreignFarm = new Farm(foreignOwnerId);
        assertTrue(foreignFarm.placeOn(foreignFarmHex));
        Worker foreignWorker = new Worker(foreignOwnerId, foreignFarmHex);
        assertTrue(new WorkerController().stationWorker(foreignWorker, 1));
        GameState state = new GameState(map, playerId, new DeterministicRandom(24L),
                townHall, List.of(foreignWorker));

        new TurnController(state).endTurn();

        assertEquals(1, townHall.getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(1, townHall.getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(0, foreignFarm.getLastTurnYield());
        assertEquals(foreignWorker.getMaxActionPoints() - 1, foreignWorker.getActionPoints());
        assertEquals(List.of(), state.getPlayerUnits());
        assertEquals(List.of(foreignWorker), state.getUnitsOwnedBy(foreignOwnerId));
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
        assertEquals(builder.getMaxActionPoints() - 2, builder.getActionPoints());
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

        assertTrue(loaded.getPlayerTownHall().getProductionQueue().getActiveCommand().isPresent());
        assertEquals(UnitType.WORKER.getDisplayName(),
                loaded.getPlayerTownHall().getProductionQueue().getActiveCommand().orElseThrow().getName());
        assertEquals(state.getPlayerId(), loaded.getPlayerId());
        assertEquals(townHallId, loaded.getPlayerTownHall().getId());
        assertEquals(unitIds, loaded.getActiveUnits().stream().map(unit -> unit.getId()).toList());
        assertEquals(unitIds.get(0), loaded.findUnit(unitIds.get(0)).orElseThrow().getId());
        for (int index = 0; index < 32; index++) {
            assertEquals(state.getRandomSource().nextInt(10_000), loaded.getRandomSource().nextInt(10_000));
        }
    }

    @Test
    void unitProductionAndTechnologyResearchUseIndependentLanes() {
        GameState state = new GameInitializer().setupNewGame(30L);
        ProductionController controller = new ProductionController(state);

        assertTrue(controller.queueUnit(UnitType.WORKER));
        assertEquals(40, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertTrue(controller.queueTechnology(TechnologyType.STONE_MINE_TECH));
        assertEquals(30, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
        assertFalse(controller.getTechnologyAvailability(TechnologyType.STONE_MINE_TECH).available());
        assertFalse(controller.getUnitAvailability(UnitType.BUILDER).available());
        assertEquals(ProductionCommandType.UNIT,
                state.getPlayerTownHall().getProductionQueue().getActiveProductionCommand().orElseThrow().getType());
        assertEquals(ProductionCommandType.TECHNOLOGY,
                state.getPlayerTownHall().getProductionQueue().getActiveResearchCommand().orElseThrow().getType());
        assertEquals(2, state.getPlayerTownHall().getProductionQueue().getActiveCommands().size());
    }

    @Test
    void parallelProductionAndResearchSurviveSaveAndCompleteOnTheirOwnSchedules(@TempDir Path tempDirectory) {
        GameState state = new GameInitializer().setupNewGame(30_030L);
        ProductionController controller = new ProductionController(state);
        assertTrue(controller.queueUnit(UnitType.WORKER));
        assertTrue(controller.queueTechnology(TechnologyType.STONE_MINE_TECH));
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("parallel-queue.dat"));
        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();
        int initialUnitCount = loaded.getActiveUnits().size();

        new TurnController(loaded).endTurn();
        assertEquals(1, loaded.getPlayerTownHall().getProductionQueue()
                .getActiveProductionCommand().orElseThrow().getTurnsRemaining());
        assertEquals(2, loaded.getPlayerTownHall().getProductionQueue()
                .getActiveResearchCommand().orElseThrow().getTurnsRemaining());

        new TurnController(loaded).endTurn();
        assertTrue(loaded.getPlayerTownHall().getProductionQueue().getActiveProductionCommand().isEmpty());
        assertEquals(initialUnitCount + 1, loaded.getActiveUnits().size());
        assertEquals(1, loaded.getPlayerTownHall().getProductionQueue()
                .getActiveResearchCommand().orElseThrow().getTurnsRemaining());

        new TurnController(loaded).endTurn();
        assertTrue(loaded.getPlayerTownHall().getProductionQueue().getActiveResearchCommand().isEmpty());
        assertTrue(loaded.getPlayerTownHall().getTechnologyManager()
                .isUnlocked(TechnologyType.STONE_MINE_TECH));
    }

    @Test
    void insufficientResourcesRejectCommandWithoutMutation() {
        GameState state = new GameInitializer().setupNewGame(29L);
        TownHall townHall = state.getPlayerTownHall();

        assertFalse(new ProductionController(state).queueTownHallUpgrade(TownHallLevel.SETTLEMENT));
        assertEquals(50, townHall.getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(20, townHall.getTreasury().getAmount(ResourceType.STONE));
        assertTrue(townHall.getProductionQueue().canAcceptCommand());
    }

    @Test
    void cancellationDoesNotRefundResourcesAndReleasesTheQueue() {
        GameState state = new GameInitializer().setupNewGame(31L);
        ProductionController controller = new ProductionController(state);

        assertTrue(controller.queueUnit(UnitType.WORKER));
        var cancelledCommand = state.getPlayerTownHall().getProductionQueue().getActiveCommand().orElseThrow();
        assertTrue(controller.cancelActiveCommand());

        assertEquals(ProductionCommandStatus.CANCELLED, cancelledCommand.getStatus());
        assertEquals(40, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertTrue(state.getPlayerTownHall().getProductionQueue().canAcceptCommand());
        assertTrue(controller.queueUnit(UnitType.BUILDER));
        assertEquals(35, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
    }

    @Test
    void technologyResearchCompletesAfterItsExactTurnCost() {
        GameState state = new GameInitializer().setupNewGame(32L);
        ProductionController controller = new ProductionController(state);

        assertTrue(controller.queueTechnology(TechnologyType.STONE_MINE_TECH));
        assertEquals(30, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();
        assertFalse(state.getPlayerTownHall().getTechnologyManager()
                .isUnlocked(TechnologyType.STONE_MINE_TECH));
        new TurnController(state).endTurn();

        assertTrue(state.getPlayerTownHall().getTechnologyManager()
                .isUnlocked(TechnologyType.STONE_MINE_TECH));
        assertTrue(state.getPlayerTownHall().getProductionQueue().canAcceptCommand());
    }

    @Test
    void townHallUpgradeAppliesLevelBenefitsAfterCompletion() {
        GameState state = new GameInitializer().setupNewGame(33L);
        TownHall townHall = state.getPlayerTownHall();
        ProductionController controller = new ProductionController(state);
        townHall.getTreasury().addResource(ResourceType.STONE, 30);
        assertEquals(50, townHall.applyDamage(60));

        assertTrue(controller.queueTownHallUpgrade(TownHallLevel.SETTLEMENT));
        assertEquals(0, townHall.getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(0, townHall.getTreasury().getAmount(ResourceType.STONE));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();
        assertEquals(TownHallLevel.BASE_CAMP, townHall.getLevel());
        new TurnController(state).endTurn();

        assertEquals(TownHallLevel.SETTLEMENT, townHall.getLevel());
        assertEquals(200, townHall.getTreasury().getInventory(ResourceType.FOOD).getMaxCapacity());
        assertEquals(15, townHall.getBaseUnitCap());
        assertEquals(200, townHall.getHealth());
    }

    @Test
    void steelToolsAppliesFlooredMineEfficiency() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex mineHex = hex(0, 1, TerrainType.PLAINS, ResourceType.STONE);
        GameMap map = new GameMap(new Hex[][]{{townHex, mineHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        townHall.getTechnologyManager().unlockTechnology(TechnologyType.STEEL_TOOLS);
        townHall.getTreasury().addResource(ResourceType.WOOD, 10);
        StoneMine mine = new StoneMine(ownerId);
        assertTrue(mine.placeOn(mineHex));
        Worker worker = new Worker(ownerId, mineHex);
        assertTrue(mine.stationWorker(worker, 1));
        GameState state = new GameState(map, ownerId, new DeterministicRandom(36L), townHall, List.of(worker));

        new TurnController(state).endTurn();

        assertEquals(3, mine.getLastTurnYield());
        assertEquals(3, townHall.getTreasury().getAmount(ResourceType.STONE));
        assertEquals(497, mineHex.getResourceCapacity());
    }

    @Test
    void blockedUnitCompletionRemainsActiveForRetry() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        townHall.getTreasury().addResource(ResourceType.FOOD, 20);
        GameState state = new GameState(new GameMap(new Hex[][]{{townHex}}), ownerId,
                new DeterministicRandom(34L), townHall, List.of());

        assertTrue(new ProductionController(state).queueUnit(UnitType.WORKER));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();

        var command = townHall.getProductionQueue().getActiveCommand().orElseThrow();
        assertEquals(0, command.getTurnsRemaining());
        assertEquals(ProductionCommandStatus.ACTIVE, command.getStatus());
    }

    @Test
    void defensiveArchitectureAppliesItsPermanentTownHallBenefits() {
        GameState state = new GameInitializer().setupNewGame(35L);
        TownHall townHall = state.getPlayerTownHall();
        assertTrue(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        assertTrue(townHall.upgradeTo(TownHallLevel.CAPITAL));
        townHall.getTreasury().addResource(ResourceType.STONE, 100);

        assertTrue(new ProductionController(state)
                .queueTechnology(TechnologyType.DEFENSIVE_ARCHITECTURE));
        for (int turn = 0; turn < TechnologyType.DEFENSIVE_ARCHITECTURE.getRequiredTurns(); turn++) {
            new TurnController(state).endTurn();
        }

        assertTrue(townHall.getTechnologyManager().isUnlocked(TechnologyType.DEFENSIVE_ARCHITECTURE));
        assertEquals(350, townHall.getMaxHealth());
        assertEquals(30, townHall.getDefense());
        assertTrue(state.getGameMap().getEdges().stream()
                .filter(edge -> edge.contains(townHall.getCurrentHex()))
                .allMatch(edge -> edge.getWall().filter(wall -> wall.protects(
                        townHall.getCurrentHex(), townHall.getOwnerId())).isPresent()));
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
        int initialUnitCount = state.getPlayerUnits().size();

        assertTrue(new ProductionController(state).queueUnit(UnitType.WORKER));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();

        assertEquals(initialUnitCount + 1, state.getPlayerUnits().size());
        assertTrue(state.getPlayerUnits().stream().allMatch(state::isPlayerOwned));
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
    void defaultMapUsesExpandedStandardDimensions() {
        GameState state = new GameInitializer().setupNewGame(37L);

        assertEquals(32, state.getGameMap().getWidth());
        assertEquals(32, state.getGameMap().getHeight());
        assertEquals(1_024, state.getGameMap().getAllHexes().size());
    }

    @Test
    void customMapSettingsDriveDimensionsAndFeatureScaling() {
        MapGenerationSettings settings = new MapGenerationSettings(24, 30);
        GameState state = new GameInitializer(() -> 38L, settings).setupNewGame();

        assertEquals(24, state.getGameMap().getWidth());
        assertEquals(30, state.getGameMap().getHeight());
        assertEquals(720, settings.area());
        assertEquals(7, settings.scaleFeatureCount(4));
        assertEquals(5, settings.scaleFeatureCount(3));
        assertThrows(IllegalArgumentException.class, () -> new MapGenerationSettings(11, 32));
        assertThrows(IllegalArgumentException.class, () -> new MapGenerationSettings(32, 65));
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
        assertEquals(explorer.getMaxActionPoints() - 3, explorer.getActionPoints());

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
    void militaryStacksEnforceAssignmentPerKindLimits() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);

        assertSame(hex, new Swordsman(ownerId, hex).getCurrentHex());
        assertSame(hex, new Swordsman(ownerId, hex).getCurrentHex());
        assertSame(hex, new Archer(ownerId, hex).getCurrentHex());
        assertThrows(IllegalArgumentException.class, () -> new Swordsman(ownerId, hex));
        assertSame(hex, new Archer(ownerId, hex).getCurrentHex());
        assertSame(hex, new Cavalry(ownerId, hex).getCurrentHex());
        assertSame(hex, new Catapult(ownerId, hex).getCurrentHex());
        assertThrows(IllegalArgumentException.class, () -> new Archer(ownerId, hex));
        assertThrows(IllegalArgumentException.class, () -> new Cavalry(ownerId, hex));
        assertThrows(IllegalArgumentException.class, () -> new Catapult(ownerId, hex));
        assertEquals(6, hex.getUnitCount());
    }

    @Test
    void combatSortsDiceAndAppliesPriorityDamageImmediately() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(attackerHex));
        Swordsman attackerSwordsman = new Swordsman(playerId, attackerHex);
        Archer attackerArcher = new Archer(playerId, attackerHex);
        Swordsman defenderSwordsman = new Swordsman(enemyId, defenderHex);
        Archer defenderArcher = new Archer(enemyId, defenderHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(40L), townHall,
                List.of(attackerSwordsman, attackerArcher, defenderSwordsman, defenderArcher));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(1, 6, 5, 4));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        assertTrue(result.successful());
        assertEquals(List.of(6, 1), result.attackerRolls().stream().map(roll -> roll.value()).toList());
        assertEquals(List.of(5, 4), result.defenderRolls().stream().map(roll -> roll.value()).toList());
        assertEquals(CombatSide.ATTACKER, result.comparisons().get(0).winner());
        assertEquals(CombatSide.DEFENDER, result.comparisons().get(1).winner());
        assertFalse(attackerSwordsman.isAlive());
        assertFalse(defenderSwordsman.isAlive());
        assertTrue(attackerArcher.isAlive());
        assertTrue(defenderArcher.isAlive());
        assertEquals(List.of(attackerArcher, defenderArcher), state.getActiveUnits());
    }

    @Test
    void rangedCombatUsesOnlyArchersAtDistanceTwo() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex middleHex = hex(0, 1, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 2, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, middleHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(middleHex));
        Swordsman swordsman = new Swordsman(playerId, attackerHex);
        Archer archer = new Archer(playerId, attackerHex);
        Cavalry defender = new Cavalry(enemyId, defenderHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(41L), townHall,
                List.of(swordsman, archer, defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 1));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        assertTrue(result.successful());
        assertEquals(1, result.attackerRolls().size());
        assertEquals(MilitaryUnitKind.ARCHER, result.attackerRolls().get(0).unitKind());
        assertEquals(1, archer.getActionPoints());
        assertEquals(2, swordsman.getActionPoints());
        assertEquals(50, defender.getHitPoints());
        assertEquals(1, defender.getRemainingCombatHits());
    }

    @Test
    void protectingWallAddsCappedDefenseDiceBonus() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(attackerHex));
        Swordsman attacker = new Swordsman(playerId, attackerHex);
        Swordsman defender = new Swordsman(enemyId, defenderHex);
        assertTrue(map.getEdge(attackerHex, defenderHex).orElseThrow()
                .placeWall(new Wall(enemyId), defenderHex));
        GameState state = new GameState(map, playerId, new DeterministicRandom(42L), townHall,
                List.of(attacker, defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 5));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        assertEquals(5, result.defenderRolls().get(0).naturalValue());
        assertEquals(2, result.defenderRolls().get(0).modifier());
        assertEquals(6, result.defenderRolls().get(0).value());
        assertEquals(CombatSide.DEFENDER, result.comparisons().get(0).winner());
        assertFalse(attacker.isAlive());
    }

    @Test
    void structureCombatUsesFixedDamageAndCatapultSiegeDamage() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall playerTownHall = new TownHall(playerId, 100, 10);
        assertTrue(playerTownHall.placeOn(attackerHex));
        Swordsman swordsman = new Swordsman(playerId, attackerHex);
        Catapult catapult = new Catapult(playerId, attackerHex);
        Stable enemyStable = new Stable(enemyId);
        assertTrue(enemyStable.placeOn(defenderHex));
        GameState state = new GameState(map, playerId, new DeterministicRandom(43L), playerTownHall,
                List.of(swordsman, catapult));

        var result = new CombatController(state).attackBuilding(attackerHex, defenderHex);

        assertTrue(result.successful());
        assertEquals(CombatTargetType.BUILDING, result.targetType());
        assertTrue(result.attackerRolls().isEmpty());
        assertEquals(25, result.structureDamage());
        assertEquals(95, enemyStable.getHitPoints());
        assertEquals(1, swordsman.getActionPoints());
        assertEquals(1, catapult.getActionPoints());
    }

    @Test
    void tiesFavorDefendersAndUnmatchedDiceAreIgnored() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(attackerHex));
        Swordsman attacker = new Swordsman(playerId, attackerHex);
        Archer unmatchedArcher = new Archer(playerId, attackerHex);
        Swordsman defender = new Swordsman(enemyId, defenderHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(46L), townHall,
                List.of(attacker, unmatchedArcher, defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(4, 2, 4));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        assertEquals(1, result.comparisons().size());
        assertEquals(CombatSide.DEFENDER, result.comparisons().get(0).winner());
        assertEquals(1, result.attackerHitsTaken());
        assertEquals(0, result.defenderHitsTaken());
        assertFalse(attacker.isAlive());
        assertTrue(unmatchedArcher.isAlive());
        assertTrue(defender.isAlive());
    }

    @Test
    void rejectedCombatDoesNotConsumeActionPoints() {
        OwnerId playerId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex friendlyHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, friendlyHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(attackerHex));
        Swordsman attacker = new Swordsman(playerId, attackerHex);
        Swordsman friendly = new Swordsman(playerId, friendlyHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(47L), townHall,
                List.of(attacker, friendly));

        var result = new CombatController(state).attackUnits(attackerHex, friendlyHex);

        assertFalse(result.successful());
        assertEquals(attacker.getMaxActionPoints(), attacker.getActionPoints());
        assertEquals(friendly.getMaxActionPoints(), friendly.getActionPoints());
        assertTrue(attacker.isAlive());
        assertTrue(friendly.isAlive());
    }

    @Test
    void protectingWallMustBeDestroyedBeforeItsBuilding() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(attackerHex));
        Swordsman swordsman = new Swordsman(playerId, attackerHex);
        Stable enemyStable = new Stable(enemyId);
        assertTrue(enemyStable.placeOn(defenderHex));
        assertTrue(map.getEdge(attackerHex, defenderHex).orElseThrow()
                .placeWall(new Wall(enemyId), defenderHex));
        GameState state = new GameState(map, playerId, new DeterministicRandom(48L), townHall,
                List.of(swordsman));

        var result = new CombatController(state).attackBuilding(attackerHex, defenderHex);

        assertFalse(result.successful());
        assertEquals(swordsman.getMaxActionPoints(), swordsman.getActionPoints());
        assertEquals(enemyStable.getMaxHitPoints(), enemyStable.getHitPoints());
    }

    @Test
    void cavalryProductionRequiresAnActiveStable() {
        GameState state = new GameInitializer().setupNewGame(44L);
        TownHall townHall = state.getPlayerTownHall();
        assertTrue(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        townHall.getTreasury().addResource(ResourceType.IRON, 10);
        assertFalse(new ProductionController(state).queueUnit(UnitType.CAVALRY));

        Hex stableHex = state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getBuilding() == null && hex.getTerrainType() == TerrainType.PLAINS)
                .findFirst().orElseThrow();
        Stable stable = new Stable(state.getPlayerId());
        assertTrue(stable.placeOn(stableHex));
        assertTrue(new ProductionController(state).queueUnit(UnitType.CAVALRY));
    }

    @Test
    void savePreservesMilitaryHealthActionPointsAndHexLinks(@TempDir Path tempDirectory) {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Cavalry cavalry = new Cavalry(ownerId, unitHex);
        assertEquals(1, cavalry.applyDamage(1));
        cavalry.decreaseActionPoints(2);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(45L), townHall, List.of(cavalry));
        GameSaveManager saveManager = new GameSaveManager(tempDirectory.resolve("combat-save.dat"));

        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();
        Cavalry loadedCavalry = (Cavalry) loaded.findUnit(cavalry.getId()).orElseThrow();

        assertEquals(99, loadedCavalry.getHitPoints());
        assertEquals(2, loadedCavalry.getRemainingCombatHits());
        assertEquals(100, loadedCavalry.getMaxHitPoints());
        assertEquals(2, loadedCavalry.getActionPoints());
        assertSame(loaded.getGameMap().getHex(0, 1), loadedCavalry.getCurrentHex());
        assertTrue(loadedCavalry.getCurrentHex().containsUnit(loadedCavalry));
        assertTrue(loadedCavalry.isOwnedBy(ownerId));
        assertEquals(state.getRandomSource().nextInt(10_000), loaded.getRandomSource().nextInt(10_000));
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
