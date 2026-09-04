package support;

import controller.GameInitializer;
import controller.TurnController;
import controller.combat.CombatController;
import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.turn.TurnContext;
import controller.turn.TurnEventBus;
import controller.turn.TurnPhase;
import controller.turn.TurnPhaseExecutionException;
import controller.turn.TurnSubscription;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import controller.tribe.TribeController;
import controller.trade.TradeController;
import model.buildings.Bazaar;
import model.buildings.BuildingType;
import model.buildings.Dock;
import model.buildings.Farm;
import model.buildings.Outpost;
import model.buildings.StoneMine;
import model.buildings.Stable;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.buildings.TradingPost;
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
import model.resources.Inventory;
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
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.mission.MissionStatus;
import model.tribe.relation.TribeRelationStatus;
import model.trade.BazaarTradeTier;
import model.trade.TradeOffer;
import model.notification.NotificationType;
import util.GameSaveManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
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
        productionAndResearchUseIndependentLanes();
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
        militaryStacksEnforceAssignmentPerKindLimits();
        combatSortsDiceAndAppliesPriorityDamageImmediately();
        rangedCombatUsesOnlyArchersAtDistanceTwo();
        protectingWallAddsCappedDefenseDiceBonus();
        tiesFavorDefendersAndUnmatchedDiceAreIgnored();
        rejectedCombatDoesNotConsumeActionPoints();
        structureCombatUsesFixedDamageAndCatapultSiegeDamage();
        protectingWallMustBeDestroyedBeforeItsBuilding();
        cavalryProductionRequiresAnActiveStable();
        savePreservesMilitaryHealthActionPointsAndHexLinks();
        savePreservesRoadRiverWallAndMapObjectLinks();
        savePreservesUnitStacksAndHexLinks();
        savePreservesAnActiveProductionCommand();
        newGamesCreateFiveDeterministicNeutralTribes();
        relationStatesRespectThresholdsAndExplicitAlliance();
        giftsSpendResourcesAndImproveRelations();
        allianceRulesRejectIncompatibleTribes();
        resourceDeliveryMissionCompletesAndRewardsAtomically();
        expiredMissionFailsAndAppliesCooldown();
        repeatedMilitaryIntrusionDamagesRelationsAfterWarning();
        militaryAidMissionTracksCombatAndCreatesAuxiliaryUnits();
        roadAndDockObjectivesAreDetectedAutomatically();
        enemyTribeRebuildsAGuardianAfterThreeTurns();
        destroyingCampCreatesOutpostTerritoryAndLoot();
        savePreservesTribeRelationsMissionAndCampLinks();
        alliedTribesApplyPermanentEconomicAndCombatBenefits();
        warriorTribeUsesAggressiveStrategyDuringWar();
        bazaarTradesUseFixedTiersAndFlooredRates();
        failedTradesDoNotMutateStateOrConsumeTheTarget();
        tradingPostsRequirePlayerTerritory();
        tribeTradeRequiresRelationshipAndSupportedResources();
        warriorTribesNeverOfferTrade();
        missionAndTraderAllianceBonusesComposeForTribeTrade();
        eachTradeTargetHasAnIndependentPerTurnLimit();
        tradeTargetsBecomeAvailableOnTheNextTurn();
        savePreservesTradeLedgerAndTradingBuildingLinks();
        newGamesCreateDeterministicTradingPostsAndUnlockBazaarAtSettlement();
        System.out.println("BASELINE_REGRESSION_OK: 67 scenarios passed");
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
        require(builder.getActionPoints() == builder.getMaxActionPoints() - 1);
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

        require(townHall.getTreasury().getAmount(ResourceType.FOOD) == 5);
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 52);
        require(farm.getLastTurnYield() == 4);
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
        require(townHall.getTreasury().getAmount(ResourceType.WOOD) == 3);
        require(foreignFarm.getLastTurnYield() == 0);
        require(foreignWorker.getActionPoints() == foreignWorker.getMaxActionPoints() - 1);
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
        require(builder.getActionPoints() == builder.getMaxActionPoints() - 2);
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

    private static void productionAndResearchUseIndependentLanes() {
        GameState state = new GameInitializer().setupNewGame(30L);
        ProductionController controller = new ProductionController(state);

        require(controller.queueUnit(UnitType.WORKER));
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) == 40);
        require(controller.queueTechnology(TechnologyType.STONE_MINE_TECH));
        require(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD) == 30);
        require(!controller.getTechnologyAvailability(TechnologyType.STONE_MINE_TECH).available());
        require(!controller.getUnitAvailability(UnitType.BUILDER).available());
        require(state.getPlayerTownHall().getProductionQueue().getActiveProductionCommand().orElseThrow().getType()
                == ProductionCommandType.UNIT);
        require(state.getPlayerTownHall().getProductionQueue().getActiveResearchCommand().orElseThrow().getType()
                == ProductionCommandType.TECHNOLOGY);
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
        int initialUnitCount = state.getPlayerUnits().size();

        require(new ProductionController(state).queueUnit(UnitType.WORKER));
        new TurnController(state).endTurn();
        new TurnController(state).endTurn();

        require(state.getPlayerUnits().size() == initialUnitCount + 1);
        require(state.getPlayerUnits().stream().allMatch(state::isPlayerOwned));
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

        require(state.getGameMap().getWidth() == 40);
        require(state.getGameMap().getHeight() == 32);
        require(state.getGameMap().getAllHexes().size() == 1_280);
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
        require(explorer.getActionPoints() == explorer.getMaxActionPoints() - 3);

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

    private static void militaryStacksEnforceAssignmentPerKindLimits() {
        OwnerId ownerId = OwnerId.create();
        Hex hex = hex(0, 0, TerrainType.PLAINS, null);

        require(new Swordsman(ownerId, hex).getCurrentHex() == hex);
        require(new Swordsman(ownerId, hex).getCurrentHex() == hex);
        require(new Archer(ownerId, hex).getCurrentHex() == hex);
        requireThrows(() -> new Swordsman(ownerId, hex));
        require(new Archer(ownerId, hex).getCurrentHex() == hex);
        require(new Cavalry(ownerId, hex).getCurrentHex() == hex);
        require(new Catapult(ownerId, hex).getCurrentHex() == hex);
        requireThrows(() -> new Archer(ownerId, hex));
        requireThrows(() -> new Cavalry(ownerId, hex));
        requireThrows(() -> new Catapult(ownerId, hex));
        require(hex.getUnitCount() == 6);
    }

    private static void combatSortsDiceAndAppliesPriorityDamageImmediately() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(attackerHex));
        Swordsman attackerSwordsman = new Swordsman(playerId, attackerHex);
        Archer attackerArcher = new Archer(playerId, attackerHex);
        Swordsman defenderSwordsman = new Swordsman(enemyId, defenderHex);
        Archer defenderArcher = new Archer(enemyId, defenderHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(40L), townHall,
                List.of(attackerSwordsman, attackerArcher, defenderSwordsman, defenderArcher));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(1, 6, 5, 4));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        require(result.successful());
        require(result.attackerRolls().stream().mapToInt(roll -> roll.value()).boxed().toList()
                .equals(List.of(6, 1)));
        require(result.defenderRolls().stream().mapToInt(roll -> roll.value()).boxed().toList()
                .equals(List.of(5, 4)));
        require(result.comparisons().get(0).winner() == CombatSide.ATTACKER);
        require(result.comparisons().get(1).winner() == CombatSide.DEFENDER);
        require(!attackerSwordsman.isAlive());
        require(!defenderSwordsman.isAlive());
        require(attackerArcher.isAlive());
        require(defenderArcher.isAlive());
        require(state.getActiveUnits().equals(List.of(attackerArcher, defenderArcher)));
    }

    private static void rangedCombatUsesOnlyArchersAtDistanceTwo() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex middleHex = hex(0, 1, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 2, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, middleHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(middleHex));
        Swordsman swordsman = new Swordsman(playerId, attackerHex);
        Archer archer = new Archer(playerId, attackerHex);
        Cavalry defender = new Cavalry(enemyId, defenderHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(41L), townHall,
                List.of(swordsman, archer, defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 1));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        require(result.successful());
        require(result.attackerRolls().size() == 1);
        require(result.attackerRolls().get(0).unitKind() == MilitaryUnitKind.ARCHER);
        require(archer.getActionPoints() == 1);
        require(swordsman.getActionPoints() == 2);
        require(defender.getHitPoints() == 50);
        require(defender.getRemainingCombatHits() == 1);
    }

    private static void protectingWallAddsCappedDefenseDiceBonus() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(attackerHex));
        Swordsman attacker = new Swordsman(playerId, attackerHex);
        Swordsman defender = new Swordsman(enemyId, defenderHex);
        require(map.getEdge(attackerHex, defenderHex).orElseThrow()
                .placeWall(new Wall(enemyId), defenderHex));
        GameState state = new GameState(map, playerId, new DeterministicRandom(42L), townHall,
                List.of(attacker, defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 5));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        require(result.defenderRolls().get(0).naturalValue() == 5);
        require(result.defenderRolls().get(0).modifier() == 2);
        require(result.defenderRolls().get(0).value() == 6);
        require(result.comparisons().get(0).winner() == CombatSide.DEFENDER);
        require(!attacker.isAlive());
    }

    private static void structureCombatUsesFixedDamageAndCatapultSiegeDamage() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall playerTownHall = new TownHall(playerId, 100, 10);
        require(playerTownHall.placeOn(attackerHex));
        Swordsman swordsman = new Swordsman(playerId, attackerHex);
        Catapult catapult = new Catapult(playerId, attackerHex);
        Stable enemyStable = new Stable(enemyId);
        require(enemyStable.placeOn(defenderHex));
        GameState state = new GameState(map, playerId, new DeterministicRandom(43L), playerTownHall,
                List.of(swordsman, catapult));

        var result = new CombatController(state).attackBuilding(attackerHex, defenderHex);

        require(result.successful());
        require(result.targetType() == CombatTargetType.BUILDING);
        require(result.attackerRolls().isEmpty());
        require(result.structureDamage() == 25);
        require(enemyStable.getHitPoints() == 95);
        require(swordsman.getActionPoints() == 1);
        require(catapult.getActionPoints() == 1);
    }

    private static void tiesFavorDefendersAndUnmatchedDiceAreIgnored() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(attackerHex));
        Swordsman attacker = new Swordsman(playerId, attackerHex);
        Archer unmatchedArcher = new Archer(playerId, attackerHex);
        Swordsman defender = new Swordsman(enemyId, defenderHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(46L), townHall,
                List.of(attacker, unmatchedArcher, defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(4, 2, 4));
        CombatResolver resolver = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain());

        var result = resolver.attackUnits(attackerHex, defenderHex);

        require(result.comparisons().size() == 1);
        require(result.comparisons().get(0).winner() == CombatSide.DEFENDER);
        require(result.attackerHitsTaken() == 1);
        require(result.defenderHitsTaken() == 0);
        require(!attacker.isAlive());
        require(unmatchedArcher.isAlive());
        require(defender.isAlive());
    }

    private static void rejectedCombatDoesNotConsumeActionPoints() {
        OwnerId playerId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex friendlyHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, friendlyHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(attackerHex));
        Swordsman attacker = new Swordsman(playerId, attackerHex);
        Swordsman friendly = new Swordsman(playerId, friendlyHex);
        GameState state = new GameState(map, playerId, new DeterministicRandom(47L), townHall,
                List.of(attacker, friendly));

        var result = new CombatController(state).attackUnits(attackerHex, friendlyHex);

        require(!result.successful());
        require(attacker.getActionPoints() == attacker.getMaxActionPoints());
        require(friendly.getActionPoints() == friendly.getMaxActionPoints());
        require(attacker.isAlive());
        require(friendly.isAlive());
    }

    private static void protectingWallMustBeDestroyedBeforeItsBuilding() {
        OwnerId playerId = OwnerId.create();
        OwnerId enemyId = OwnerId.create();
        Hex attackerHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex defenderHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{attackerHex, defenderHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        require(townHall.placeOn(attackerHex));
        Swordsman swordsman = new Swordsman(playerId, attackerHex);
        Stable enemyStable = new Stable(enemyId);
        require(enemyStable.placeOn(defenderHex));
        require(map.getEdge(attackerHex, defenderHex).orElseThrow()
                .placeWall(new Wall(enemyId), defenderHex));
        GameState state = new GameState(map, playerId, new DeterministicRandom(48L), townHall,
                List.of(swordsman));

        var result = new CombatController(state).attackBuilding(attackerHex, defenderHex);

        require(!result.successful());
        require(swordsman.getActionPoints() == swordsman.getMaxActionPoints());
        require(enemyStable.getHitPoints() == enemyStable.getMaxHitPoints());
    }

    private static void cavalryProductionRequiresAnActiveStable() {
        GameState state = new GameInitializer().setupNewGame(44L);
        TownHall townHall = state.getPlayerTownHall();
        require(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        townHall.getTreasury().addResource(ResourceType.IRON, 10);
        require(!new ProductionController(state).queueUnit(UnitType.CAVALRY));

        Hex stableHex = state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getBuilding() == null && hex.getTerrainType() == TerrainType.PLAINS)
                .findFirst().orElseThrow();
        Stable stable = new Stable(state.getPlayerId());
        require(stable.placeOn(stableHex));
        require(new ProductionController(state).queueUnit(UnitType.CAVALRY));
    }

    private static void savePreservesMilitaryHealthActionPointsAndHexLinks() throws Exception {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex unitHex = hex(0, 1, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        require(townHall.placeOn(townHex));
        Cavalry cavalry = new Cavalry(ownerId, unitHex);
        require(cavalry.applyDamage(1) == 1);
        cavalry.decreaseActionPoints(2);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(45L), townHall, List.of(cavalry));
        Path saveFile = Files.createTempFile("civilization6-combat-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(state));
            GameState loaded = saveManager.load().orElseThrow();
            Cavalry loadedCavalry = (Cavalry) loaded.findUnit(cavalry.getId()).orElseThrow();

            require(loadedCavalry.getHitPoints() == 99);
            require(loadedCavalry.getRemainingCombatHits() == 2);
            require(loadedCavalry.getMaxHitPoints() == 100);
            require(loadedCavalry.getActionPoints() == 2);
            require(loadedCavalry.getCurrentHex() == loaded.getGameMap().getHex(0, 1));
            require(loadedCavalry.getCurrentHex().containsUnit(loadedCavalry));
            require(loadedCavalry.isOwnedBy(ownerId));
            require(state.getRandomSource().nextInt(10_000) == loaded.getRandomSource().nextInt(10_000));
        } finally {
            Files.deleteIfExists(saveFile);
        }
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

    private static void newGamesCreateFiveDeterministicNeutralTribes() {
        GameState first = new GameInitializer().setupNewGame(5_005L);
        GameState second = new GameInitializer().setupNewGame(5_005L);

        require(first.getTribes().size() == TribeType.values().length);
        require(first.getTribes().stream().map(Tribe::getType).distinct().count() == TribeType.values().length);
        require(first.getTribes().stream().allMatch(tribe -> tribe.getCampHex().getBuilding() == tribe.getCamp()));
        require(first.getTribes().stream().allMatch(tribe -> model.map.HexUtils.distance(
                first.getGameMap(), first.getPlayerTownHall().getCurrentHex(), tribe.getCampHex()) >= 7));
        require(first.getTribes().stream()
                .map(tribe -> tribe.getType() + ":" + tribe.getCampHex().getRow() + ":" + tribe.getCampHex().getCol())
                .toList()
                .equals(second.getTribes().stream()
                        .map(tribe -> tribe.getType() + ":" + tribe.getCampHex().getRow() + ":"
                                + tribe.getCampHex().getCol())
                        .toList()));
    }

    private static void relationStatesRespectThresholdsAndExplicitAlliance() {
        TribeFixture fixture = tribeFixture(TribeType.FARMER);
        Tribe tribe = fixture.tribe();

        tribe.changeRelation(-20);
        require(tribe.getRelationStatus() == TribeRelationStatus.DISPLEASED);
        tribe.changeRelation(-30);
        require(tribe.getRelationStatus() == TribeRelationStatus.ENEMY);
        require(tribe.establishPeace());
        require(tribe.getRelationStatus() == TribeRelationStatus.NEUTRAL);
        tribe.changeRelation(80);
        require(tribe.getRelationScore() == 70);
        require(tribe.getRelationStatus() == TribeRelationStatus.FRIENDLY);
        require(tribe.formAlliance());
        require(tribe.getRelationStatus() == TribeRelationStatus.ALLIED);
        tribe.changeRelation(-1);
        require(tribe.getRelationStatus() == TribeRelationStatus.FRIENDLY);
    }

    private static void giftsSpendResourcesAndImproveRelations() {
        TribeFixture fixture = tribeFixture(TribeType.TRADER);
        Treasury treasury = fixture.state().getPlayerTownHall().getTreasury();
        treasury.addResource(ResourceType.FOOD, 50);
        treasury.addResource(ResourceType.STONE, 40);
        TribeController controller = new TribeController(fixture.state());

        require(controller.sendGift(fixture.tribe().getId(), ResourceType.FOOD, 50).successful());
        require(controller.sendGift(fixture.tribe().getId(), ResourceType.STONE, 40).successful());
        require(fixture.tribe().getRelationScore() == 22);
        require(fixture.tribe().getRelationStatus() == TribeRelationStatus.FRIENDLY);
        require(treasury.getAmount(ResourceType.FOOD) == 0);
        require(treasury.getAmount(ResourceType.STONE) == 0);
    }

    private static void allianceRulesRejectIncompatibleTribes() {
        OwnerId playerId = OwnerId.create();
        Hex[] row = new Hex[10];
        for (int index = 0; index < row.length; index++) row[index] = hex(0, index, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 200, 10);
        require(townHall.placeOn(row[0]));
        Tribe farmer = new Tribe("Farmer", TribeType.FARMER, row[6]);
        Tribe mountain = new Tribe("Mountain", TribeType.MOUNTAIN, row[9]);
        farmer.discover();
        mountain.discover();
        farmer.changeRelation(70);
        mountain.changeRelation(70);
        GameState state = new GameState(map, playerId, new DeterministicRandom(51L), townHall,
                List.of(), List.of(farmer, mountain));
        TribeController controller = new TribeController(state);

        require(controller.requestAlliance(farmer.getId()).successful());
        require(!controller.requestAlliance(mountain.getId()).successful());
        require(mountain.getRelationStatus() == TribeRelationStatus.FRIENDLY);
    }

    private static void resourceDeliveryMissionCompletesAndRewardsAtomically() {
        TribeFixture fixture = tribeFixture(TribeType.FARMER);
        Tribe tribe = fixture.tribe();
        tribe.changeRelation(20);
        require(tribe.offerMission(1));
        Treasury treasury = fixture.state().getPlayerTownHall().getTreasury();
        treasury.addResource(ResourceType.WOOD, 20);
        treasury.addResource(ResourceType.STONE, 10);
        TribeController controller = new TribeController(fixture.state());

        require(controller.acceptMission(tribe.getId()).successful());
        require(controller.fulfillMissionObjective(tribe.getId()).successful());
        require(tribe.getMission().orElseThrow().getStatus() == MissionStatus.READY_TO_TURN_IN);
        require(controller.turnInMission(tribe.getId()).successful());
        require(tribe.getMission().orElseThrow().getStatus() == MissionStatus.COMPLETED);
        require(tribe.getRelationScore() == 35);
        require(treasury.getAmount(ResourceType.FOOD) == 30);
        require(treasury.getAmount(ResourceType.WOOD) == 0);
        require(treasury.getAmount(ResourceType.STONE) == 0);
    }

    private static void expiredMissionFailsAndAppliesCooldown() {
        TribeFixture fixture = tribeFixture(TribeType.FARMER);
        fixture.tribe().changeRelation(20);
        require(fixture.tribe().offerMission(1));
        require(new TribeController(fixture.state()).acceptMission(fixture.tribe().getId()).successful());

        for (int index = 0; index < 6; index++) new TurnController(fixture.state()).endTurn();

        require(fixture.tribe().getMission().orElseThrow().getStatus() == MissionStatus.FAILED);
        require(fixture.tribe().getRelationScore() == 10);
        require(fixture.tribe().getMissionBlockedUntilTurn() == 11);
    }

    private static void repeatedMilitaryIntrusionDamagesRelationsAfterWarning() {
        TribeFixture fixture = tribeFixture(TribeType.TRADER);
        Swordsman intruder = new Swordsman(fixture.state().getPlayerId(),
                fixture.state().getGameMap().getHex(0, 6));
        require(fixture.state().addUnit(intruder));

        new TurnController(fixture.state()).endTurn();
        require(fixture.tribe().getRelationScore() == 0);
        require(fixture.tribe().getMilitaryIntrusionTurns() == 1);
        new TurnController(fixture.state()).endTurn();
        require(fixture.tribe().getRelationScore() == -5);
        require(fixture.tribe().getMilitaryIntrusionTurns() == 2);
    }

    private static void militaryAidMissionTracksCombatAndCreatesAuxiliaryUnits() {
        TribeFixture fixture = tribeFixture(TribeType.WARRIOR);
        fixture.tribe().changeRelation(20);
        require(fixture.tribe().offerMission(1));
        TribeController controller = new TribeController(fixture.state());
        require(controller.acceptMission(fixture.tribe().getId()).successful());
        Hex attackerHex = fixture.state().getGameMap().getHex(0, 2);
        Hex defenderHex = fixture.state().getGameMap().getHex(0, 3);
        OwnerId enemyId = OwnerId.create();
        Swordsman attackerSwordsman = new Swordsman(fixture.state().getPlayerId(), attackerHex);
        Archer attackerArcher = new Archer(fixture.state().getPlayerId(), attackerHex);
        Swordsman defenderSwordsman = new Swordsman(enemyId, defenderHex);
        Archer defenderArcher = new Archer(enemyId, defenderHex);
        require(fixture.state().addUnit(attackerSwordsman));
        require(fixture.state().addUnit(attackerArcher));
        require(fixture.state().addUnit(defenderSwordsman));
        require(fixture.state().addUnit(defenderArcher));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 6, 1, 1));

        require(new CombatResolver(fixture.state(), dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(attackerHex, defenderHex).successful());
        require(fixture.tribe().getMission().orElseThrow().getStatus() == MissionStatus.READY_TO_TURN_IN);
        require(controller.turnInMission(fixture.tribe().getId()).successful());
        require(fixture.state().getPlayerMilitaryUnits().size() == 5);
        require(fixture.tribe().getRelationScore() == 40);
    }

    private static void roadAndDockObjectivesAreDetectedAutomatically() {
        TribeFixture traderFixture = tribeFixture(TribeType.TRADER);
        traderFixture.tribe().changeRelation(20);
        require(traderFixture.tribe().offerMission(1));
        require(new TribeController(traderFixture.state()).acceptMission(traderFixture.tribe().getId()).successful());
        for (int column = 0; column <= 6; column++) {
            require(new Road(traderFixture.state().getPlayerId())
                    .placeOn(traderFixture.state().getGameMap().getHex(0, column)));
        }
        new TurnController(traderFixture.state()).endTurn();
        require(traderFixture.tribe().getMission().orElseThrow().getStatus() == MissionStatus.READY_TO_TURN_IN);

        TribeFixture coastalFixture = tribeFixture(TribeType.COASTAL);
        coastalFixture.tribe().changeRelation(20);
        require(coastalFixture.tribe().offerMission(1));
        require(new TribeController(coastalFixture.state()).acceptMission(coastalFixture.tribe().getId()).successful());
        require(new Dock(coastalFixture.state().getPlayerId())
                .placeOn(coastalFixture.state().getGameMap().getHex(0, 4)));
        new TurnController(coastalFixture.state()).endTurn();
        require(coastalFixture.tribe().getMission().orElseThrow().getStatus() == MissionStatus.READY_TO_TURN_IN);
    }

    private static void enemyTribeRebuildsAGuardianAfterThreeTurns() {
        TribeFixture fixture = tribeFixture(TribeType.FARMER);
        fixture.tribe().declareWar();

        new TurnController(fixture.state()).endTurn();
        new TurnController(fixture.state()).endTurn();
        require(fixture.state().getUnitsOwnedBy(fixture.tribe().getOwnerId()).isEmpty());
        new TurnController(fixture.state()).endTurn();

        require(fixture.state().getUnitsOwnedBy(fixture.tribe().getOwnerId()).size() == 1);
        require(fixture.tribe().getLastGuardianCreationTurn() == 3);
    }

    private static void destroyingCampCreatesOutpostTerritoryAndLoot() {
        TribeFixture fixture = tribeFixture(TribeType.FARMER);
        Hex attackerHex = fixture.state().getGameMap().getHex(0, 6);
        Swordsman swordsman = new Swordsman(fixture.state().getPlayerId(), attackerHex);
        Catapult catapult = new Catapult(fixture.state().getPlayerId(), attackerHex);
        require(fixture.state().addUnit(swordsman));
        require(fixture.state().addUnit(catapult));
        CombatResolver resolver = new CombatResolver(fixture.state());

        require(resolver.attackStructure(attackerHex, fixture.tribe().getCampHex(), CombatTargetType.BUILDING)
                .successful());
        var result = resolver.attackStructure(attackerHex, fixture.tribe().getCampHex(), CombatTargetType.BUILDING);

        require(result.successful());
        require(result.structureDestroyed());
        require(fixture.tribe().isDefeated());
        require(fixture.tribe().getCampHex().getBuilding() instanceof Outpost);
        require(fixture.state().isPlayerOwned(fixture.tribe().getCampHex().getBuilding()));
        require(fixture.tribe().getCampHex().isInsideBorder());
        require(fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) == 25);
    }

    private static void savePreservesTribeRelationsMissionAndCampLinks() throws Exception {
        TribeFixture fixture = tribeFixture(TribeType.TRADER);
        fixture.tribe().changeRelation(20);
        require(fixture.tribe().offerMission(1));
        require(new TribeController(fixture.state()).acceptMission(fixture.tribe().getId()).successful());
        Path saveFile = Files.createTempFile("civilization6-tribe-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(fixture.state()));
            GameState loaded = saveManager.load().orElseThrow();
            Tribe loadedTribe = loaded.getTribes().get(0);

            require(loadedTribe.getId().equals(fixture.tribe().getId()));
            require(loadedTribe.getRelationScore() == 20);
            require(loadedTribe.getMission().orElseThrow().getStatus() == MissionStatus.ACTIVE);
            require(loadedTribe.getCampHex() == loaded.getGameMap().getHex(0, 7));
            require(loadedTribe.getCampHex().getBuilding() == loadedTribe.getCamp());
            require(loadedTribe.getBehaviorStrategy() != null);
        } finally {
            Files.deleteIfExists(saveFile);
        }
    }

    private static void alliedTribesApplyPermanentEconomicAndCombatBenefits() {
        TribeFixture farmerFixture = tribeFixture(TribeType.FARMER);
        farmerFixture.tribe().changeRelation(70);
        require(farmerFixture.tribe().formAlliance());
        Hex farmHex = farmerFixture.state().getGameMap().getHex(0, 1);
        Farm farm = new Farm(farmerFixture.state().getPlayerId());
        require(farm.placeOn(farmHex));
        Worker worker = new Worker(farmerFixture.state().getPlayerId(), farmHex);
        require(farmerFixture.state().addUnit(worker));
        require(new WorkerController().stationWorker(worker, 1));
        farmerFixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 10);

        new TurnController(farmerFixture.state()).endTurn();
        require(farmerFixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) == 6);

        TribeFixture warriorFixture = tribeFixture(TribeType.WARRIOR);
        warriorFixture.tribe().changeRelation(70);
        require(warriorFixture.tribe().formAlliance());
        Hex attackerHex = warriorFixture.state().getGameMap().getHex(0, 4);
        Hex defenderHex = warriorFixture.state().getGameMap().getHex(0, 5);
        Swordsman attacker = new Swordsman(warriorFixture.state().getPlayerId(), attackerHex);
        Swordsman defender = new Swordsman(OwnerId.create(), defenderHex);
        require(warriorFixture.state().addUnit(attacker));
        require(warriorFixture.state().addUnit(defender));
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(1, 1));

        var result = new CombatResolver(warriorFixture.state(), dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(attackerHex, defenderHex);
        require(result.successful());
        require(result.attackerRolls().get(0).modifier() == 1);
        require(!defender.isAlive());
    }

    private static void warriorTribeUsesAggressiveStrategyDuringWar() {
        TribeFixture fixture = tribeFixture(TribeType.WARRIOR);
        fixture.tribe().declareWar();
        Swordsman guardian = new Swordsman(fixture.tribe().getOwnerId(),
                fixture.state().getGameMap().getHex(0, 6));
        Swordsman player = new Swordsman(fixture.state().getPlayerId(),
                fixture.state().getGameMap().getHex(0, 5));
        require(fixture.state().addUnit(guardian));
        require(fixture.state().addUnit(player));

        new TurnController(fixture.state()).endTurn();

        require(fixture.state().getNotificationCenter().getNotificationsForTurn(1).stream()
                .anyMatch(notification -> notification.type() == NotificationType.TRIBE_ATTACK));
        require(guardian.getActionPoints() == 1);
    }

    private static void bazaarTradesUseFixedTiersAndFlooredRates() {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 100);
        TradeController controller = new TradeController(fixture.state());

        var invalid = controller.previewBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_TWO,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 99));
        require(!invalid.successful());
        var completed = controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10));

        require(completed.successful());
        require(completed.quote().receivedAmount() == 5);
        require(fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD) == 90);
        require(fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD) == 5);
    }

    private static void failedTradesDoNotMutateStateOrConsumeTheTarget() {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        Treasury treasury = fixture.state().getPlayerTownHall().getTreasury();
        treasury.addResource(ResourceType.WOOD, 20);
        treasury.addResource(ResourceType.FOOD, treasury.getInventory(ResourceType.FOOD).getMaxCapacity());
        fixture.tradingPost().getCurrentHex().setInsideBorder(true);
        TradeController controller = new TradeController(fixture.state());

        require(!controller.tradeAtTradingPost(fixture.tradingPost().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 20)).successful());
        require(treasury.getAmount(ResourceType.WOOD) == 20);
        require(controller.getTradingPostAvailability(fixture.tradingPost().getId()).available());
    }

    private static void tradingPostsRequirePlayerTerritory() {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        TradeController controller = new TradeController(fixture.state());

        require(!controller.getTradingPostAvailability(fixture.tradingPost().getId()).available());
        fixture.tradingPost().getCurrentHex().setInsideBorder(true);
        require(controller.getTradingPostAvailability(fixture.tradingPost().getId()).available());
    }

    private static void tribeTradeRequiresRelationshipAndSupportedResources() {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        TradeController controller = new TradeController(fixture.state());
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 20);

        require(!controller.getTribeAvailability(fixture.tribe().getId()).available());
        fixture.tribe().changeRelation(20);
        require(!controller.previewTribe(fixture.tribe().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.STONE, 20)).successful());
        var completed = controller.tradeWithTribe(fixture.tribe().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 20));
        require(completed.successful());
        require(completed.quote().receivedAmount() == 15);
    }

    private static void warriorTribesNeverOfferTrade() {
        TradeFixture fixture = tradeFixture(TribeType.WARRIOR);
        fixture.tribe().changeRelation(70);

        require(!new TradeController(fixture.state()).getTribeAvailability(fixture.tribe().getId()).available());
    }

    private static void missionAndTraderAllianceBonusesComposeForTribeTrade() {
        OwnerId playerId = OwnerId.create();
        Hex[] row = new Hex[14];
        for (int index = 0; index < row.length; index++) row[index] = hex(0, index, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 1_000, 10);
        require(townHall.placeOn(row[0]));
        Tribe farmer = new Tribe("Farmer", TribeType.FARMER, row[10]);
        Tribe trader = new Tribe("Trader", TribeType.TRADER, row[13]);
        farmer.discover();
        trader.discover();
        farmer.changeRelation(20);
        farmer.addTradeRateBonusPercent(10);
        trader.changeRelation(70);
        require(trader.formAlliance());
        GameState state = new GameState(map, playerId, new DeterministicRandom(61L), townHall,
                List.of(), List.of(farmer, trader));
        townHall.getTreasury().addResource(ResourceType.WOOD, 20);

        var completed = new TradeController(state).tradeWithTribe(farmer.getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 20));
        require(completed.successful());
        require(completed.quote().baseRatePercent() == 75);
        require(completed.quote().effectiveRatePercent() == 95);
        require(completed.quote().receivedAmount() == 19);
    }

    private static void eachTradeTargetHasAnIndependentPerTurnLimit() {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        Treasury treasury = fixture.state().getPlayerTownHall().getTreasury();
        treasury.addResource(ResourceType.WOOD, 50);
        fixture.tradingPost().getCurrentHex().setInsideBorder(true);
        TradeController controller = new TradeController(fixture.state());

        require(controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10)).successful());
        require(controller.tradeAtTradingPost(fixture.tradingPost().getId(),
                new TradeOffer(ResourceType.WOOD, ResourceType.STONE, 10)).successful());
        require(!controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.IRON, 10)).successful());
    }

    private static void tradeTargetsBecomeAvailableOnTheNextTurn() {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 30);
        TradeController controller = new TradeController(fixture.state());
        TradeOffer offer = new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10);

        require(controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE, offer).successful());
        fixture.state().advanceTurn();
        require(controller.tradeAtBazaar(fixture.bazaar().getId(), BazaarTradeTier.LEVEL_ONE, offer).successful());
    }

    private static void savePreservesTradeLedgerAndTradingBuildingLinks() throws Exception {
        TradeFixture fixture = tradeFixture(TribeType.FARMER);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 20);
        require(new TradeController(fixture.state()).tradeAtBazaar(fixture.bazaar().getId(),
                BazaarTradeTier.LEVEL_ONE,
                new TradeOffer(ResourceType.WOOD, ResourceType.FOOD, 10)).successful());
        Path saveFile = Files.createTempFile("civilization6-trade-", ".dat");
        try {
            GameSaveManager saveManager = new GameSaveManager(saveFile);
            require(saveManager.save(fixture.state()));
            GameState loaded = saveManager.load().orElseThrow();
            Bazaar loadedBazaar = (Bazaar) loaded.findBuilding(fixture.bazaar().getId()).orElseThrow();

            require(loadedBazaar.getCurrentHex().getBuilding() == loadedBazaar);
            require(!new TradeController(loaded).getBazaarAvailability(loadedBazaar.getId()).available());
        } finally {
            Files.deleteIfExists(saveFile);
        }
    }

    private static void newGamesCreateDeterministicTradingPostsAndUnlockBazaarAtSettlement() {
        GameState first = new GameInitializer().setupNewGame(6_006L);
        GameState second = new GameInitializer().setupNewGame(6_006L);
        List<String> firstPosts = first.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getBuilding() instanceof TradingPost)
                .map(hex -> hex.getRow() + ":" + hex.getCol())
                .toList();
        List<String> secondPosts = second.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getBuilding() instanceof TradingPost)
                .map(hex -> hex.getRow() + ":" + hex.getCol())
                .toList();
        require(firstPosts.size() >= 2);
        require(firstPosts.equals(secondPosts));

        Hex target = hex(0, 0, TerrainType.PLAINS, null);
        TechnologyManager technologies = new TechnologyManager();
        require(!BuildingType.BAZAAR.canBuildOn(target, technologies, TownHallLevel.BASE_CAMP));
        require(BuildingType.BAZAAR.canBuildOn(target, technologies, TownHallLevel.SETTLEMENT));
        TownHall townHall = new TownHall(OwnerId.create(), 100, 10);
        require(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        require(townHall.upgradeTo(TownHallLevel.CAPITAL));
        require(townHall.getTreasury().getInventory(ResourceType.WOOD).getMaxCapacity() >= 500);
    }

    private static TradeFixture tradeFixture(TribeType type) {
        OwnerId playerId = OwnerId.create();
        Hex[] row = new Hex[10];
        for (int index = 0; index < row.length; index++) row[index] = hex(0, index, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 1_000, 10);
        require(townHall.placeOn(row[0]));
        Bazaar bazaar = new Bazaar(playerId);
        require(bazaar.placeOn(row[1]));
        TradingPost tradingPost = new TradingPost(OwnerId.create());
        require(tradingPost.placeOn(row[2]));
        Tribe tribe = new Tribe(type.getDisplayName(), type, row[9]);
        tribe.discover();
        GameState state = new GameState(map, playerId, new DeterministicRandom(60L), townHall,
                List.of(), List.of(tribe));
        return new TradeFixture(state, bazaar, tradingPost, tribe);
    }

    private record TradeFixture(GameState state, Bazaar bazaar, TradingPost tradingPost, Tribe tribe) {
    }

    private static TribeFixture tribeFixture(TribeType type) {
        OwnerId playerId = OwnerId.create();
        Hex[] row = new Hex[8];
        for (int index = 0; index < row.length; index++) row[index] = hex(0, index, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{row});
        TownHall townHall = new TownHall(playerId, 200, 10);
        require(townHall.placeOn(row[0]));
        Tribe tribe = new Tribe(type.getDisplayName(), type, row[7]);
        tribe.discover();
        GameState state = new GameState(map, playerId, new DeterministicRandom(50L), townHall,
                List.of(), List.of(tribe));
        return new TribeFixture(state, tribe);
    }

    private record TribeFixture(GameState state, Tribe tribe) {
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
