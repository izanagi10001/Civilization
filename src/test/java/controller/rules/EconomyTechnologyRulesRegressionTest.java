package controller.rules;

import controller.TurnController;
import controller.production.ProductionController;
import controller.turn.TurnContext;
import controller.turn.system.BuildingEconomySystem;
import controller.turn.system.UnitUpkeepSystem;
import model.buildings.Building;
import model.buildings.Farm;
import model.buildings.TownHallLevel;
import model.economy.TurnResourceLedger;
import model.game.GameState;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyType;
import model.units.Worker;
import org.junit.jupiter.api.Test;
import util.save.GameStateValidator;

import java.util.List;
import java.util.Map;

import static controller.rules.RulesFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class EconomyTechnologyRulesRegressionTest {
    @Test
    void safeguardStaysExactlyOneFoodAndThreeWoodAcrossAllHappinessStates() {
        for (int score : List.of(-8, -3, 0, 5)) {
            GameState state = game();
            state.getHappiness().adjustInstantly(score);
            TurnContext context = new TurnContext(state, 1);
            new BuildingEconomySystem().onTurnEvent(context);
            new UnitUpkeepSystem().onTurnEvent(context);
            assertEquals(1, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
            assertEquals(3, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
            assertEquals(0, state.getPlayerTownHall().getUpkeepCost());
        }
    }

    @Test
    void disasterShutdownStillSuspendsTownHallUntilItsExpiry() {
        GameState state = game();
        state.getPlayerTownHall().disableThroughTurn(2);
        for (int turn = 1; turn <= 3; turn++) {
            TurnContext context = new TurnContext(state, turn);
            new BuildingEconomySystem().onTurnEvent(context);
            new UnitUpkeepSystem().onTurnEvent(context);
        }
        assertEquals(1, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(3, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
    }

    @Test
    void fullFoodStoragePaysUpkeepBeforeDiscardingSafeguardSurplus() {
        GameState state = game();
        for (int i = 1; i <= 5; i++) assertTrue(state.addUnit(new Worker(state.getPlayerId(), hex(state, i))));
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.FOOD, 100);
        endTurnWithoutDisaster(state);
        assertEquals(96, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(5, state.getFoodSecurityState().getPaidFood());
        assertFalse(state.getFoodSecurityState().isStarving());
        assertEquals(-4, state.getResourceFlowReport().getNetChange(ResourceType.FOOD));
        new GameStateValidator().requireValid(state);
    }

    @Test
    void fullWoodStoragePaysBuildingUpkeepBeforeDiscardingSurplus() {
        GameState state = game();
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 100);
        for (int column = 1; column <= 3; column++) {
            assertTrue(new Farm(state.getPlayerId()).placeOn(hex(state, column)));
        }
        endTurnWithoutDisaster(state);
        assertEquals(100, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(0, state.getResourceFlowReport().getNetChange(ResourceType.WOOD));
    }

    @Test
    void buildingSurvivesFourConsecutiveMissedPaymentsAndIsRemovedOnTheFifth() {
        GameState state = game();
        for (int column = 1; column <= 3; column++) {
            assertTrue(new Farm(state.getPlayerId()).placeOn(hex(state, column)));
        }
        Farm endangeredFarm = new Farm(state.getPlayerId());
        assertTrue(endangeredFarm.placeOn(hex(state, 4)));
        assertEquals(5, Building.MAX_CONSECUTIVE_MISSED_UPKEEP_TURNS);

        for (int missedTurn = 1; missedTurn < Building.MAX_CONSECUTIVE_MISSED_UPKEEP_TURNS; missedTurn++) {
            endTurnWithoutDisaster(state);
            assertTrue(endangeredFarm.isActive(), "missed turn " + missedTurn);
            assertSame(endangeredFarm, hex(state, 4).getBuilding());
        }

        endTurnWithoutDisaster(state);

        assertFalse(endangeredFarm.isActive());
        assertNull(endangeredFarm.getCurrentHex());
        assertNull(hex(state, 4).getBuilding());
    }

    @Test
    void insufficientFoodAppliesStarvationButFullNextPaymentRestoresAp() {
        GameState state = game();
        Worker first = new Worker(state.getPlayerId(), hex(state, 1));
        Worker second = new Worker(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(first));
        assertTrue(state.addUnit(second));
        endTurnWithoutDisaster(state);
        assertTrue(state.getFoodSecurityState().isStarving());
        assertEquals(1, state.getFoodSecurityState().getFoodDeficit());
        assertEquals(2, first.getActionPoints());
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.FOOD, 1);
        endTurnWithoutDisaster(state);
        assertFalse(state.getFoodSecurityState().isStarving());
        assertEquals(4, first.getActionPoints());
        assertEquals(4, second.getActionPoints());
    }

    @Test
    void ledgerRejectsUnaffordableSpendAtomicallyAndDiscardsOnlyAtSettlement() {
        Treasury treasury = new Treasury(10);
        treasury.addResource(ResourceType.WOOD, 10);
        TurnResourceLedger resources = new TurnResourceLedger(treasury);
        resources.credit(ResourceType.WOOD, 4);
        assertEquals(14, resources.available(ResourceType.WOOD));
        assertFalse(resources.spend(ResourceType.WOOD, 15));
        assertEquals(14, resources.available(ResourceType.WOOD));
        assertEquals(10, treasury.getAmount(ResourceType.WOOD));
        assertTrue(resources.spend(ResourceType.WOOD, 6));
        assertEquals(8, treasury.getAmount(ResourceType.WOOD));
        resources.settle();
        assertEquals(8, treasury.getAmount(ResourceType.WOOD));
        resources.credit(ResourceType.WOOD, 20);
        resources.settle();
        assertEquals(10, resources.available(ResourceType.WOOD));
        resources.settle();
        assertEquals(10, resources.available(ResourceType.WOOD));
        assertThrows(IllegalArgumentException.class, () -> resources.credit(ResourceType.WOOD, -1));
        assertThrows(IllegalArgumentException.class, () -> resources.spend(ResourceType.WOOD, -1));
    }

    @Test
    void overflowCanFillNewStorageCapacityUnlockedDuringTheTurn() {
        Treasury treasury = new Treasury(10);
        TurnResourceLedger resources = new TurnResourceLedger(treasury);
        resources.credit(ResourceType.FOOD, 18);
        treasury.upgradeAllCapacities(10);
        resources.settle();
        assertEquals(18, treasury.getAmount(ResourceType.FOOD));
        assertEquals(20, treasury.getInventory(ResourceType.FOOD).getMaxCapacity());
    }

    @Test
    void townHallUpgradeUsesExactCostsTimeAndHealingWithoutStoppingSafeguard() {
        GameState state = game();
        var town = state.getPlayerTownHall();
        town.applySiegeDamage(60);
        Treasury treasury = town.getTreasury();
        treasury.addResource(ResourceType.WOOD, 50);
        treasury.addResource(ResourceType.STONE, 50);
        ProductionController production = new ProductionController(state);
        assertFalse(production.queueTownHallUpgrade(TownHallLevel.CAPITAL));
        assertTrue(production.queueTownHallUpgrade(TownHallLevel.SETTLEMENT));
        assertEquals(0, treasury.getAmount(ResourceType.WOOD));
        assertEquals(0, treasury.getAmount(ResourceType.STONE));
        for (int i = 1; i <= 3; i++) {
            endTurnWithoutDisaster(state);
            assertEquals(i, treasury.getAmount(ResourceType.FOOD));
            assertEquals(i * 3, treasury.getAmount(ResourceType.WOOD));
            assertEquals(i < 3 ? TownHallLevel.BASE_CAMP : TownHallLevel.SETTLEMENT, town.getLevel());
        }
        assertEquals(190, town.getHitPoints());
        assertEquals(200, treasury.getInventory(ResourceType.FOOD).getMaxCapacity());
        treasury.addResource(ResourceType.STONE, 100);
        treasury.addResource(ResourceType.IRON, 50);
        assertTrue(production.queueTownHallUpgrade(TownHallLevel.CAPITAL));
        assertEquals(0, treasury.getAmount(ResourceType.STONE));
        assertEquals(0, treasury.getAmount(ResourceType.IRON));
        for (int i = 1; i <= 5; i++) {
            endTurnWithoutDisaster(state);
            assertEquals(i < 5 ? TownHallLevel.SETTLEMENT : TownHallLevel.CAPITAL, town.getLevel());
        }
        assertEquals(8, treasury.getAmount(ResourceType.FOOD));
        assertEquals(24, treasury.getAmount(ResourceType.WOOD));
    }

    @Test
    void steelToolsRequiresTownLevelTwoAndBothMiningTechnologies() {
        GameState state = game();
        var town = state.getPlayerTownHall();
        town.getTreasury().addResource(ResourceType.IRON, 40);
        ProductionController production = new ProductionController(state);
        assertFalse(production.queueTechnology(TechnologyType.STEEL_TOOLS));
        assertTrue(town.upgradeTo(TownHallLevel.SETTLEMENT));
        assertTrue(production.getTechnologyAvailability(TechnologyType.STEEL_TOOLS).reason().contains("Stone Mining"));
        town.getTechnologyManager().unlockTechnology(TechnologyType.STONE_MINE_TECH);
        assertTrue(production.getTechnologyAvailability(TechnologyType.STEEL_TOOLS).reason().contains("Iron Mining"));
        assertFalse(production.queueTechnology(TechnologyType.STEEL_TOOLS));
        assertEquals(40, town.getTreasury().getAmount(ResourceType.IRON));
        town.getTechnologyManager().unlockTechnology(TechnologyType.IRON_MINE_TECH);
        assertTrue(production.queueTechnology(TechnologyType.STEEL_TOOLS));
        assertEquals(0, town.getTreasury().getAmount(ResourceType.IRON));
        for (int i = 1; i <= 3; i++) {
            endTurnWithoutDisaster(state);
            assertEquals(i == 3, town.getTechnologyManager().isUnlocked(TechnologyType.STEEL_TOOLS));
        }
        assertEquals(1.5, town.getTechnologyManager().getMineEfficiencyMultiplier());
    }

    @Test
    void eachTechnologyChargesItsListedCostAndCompletesOnItsListedTurn() {
        for (TechnologyType technology : TechnologyType.values()) {
            GameState state = game();
            var town = state.getPlayerTownHall();
            while (!town.getLevel().meets(technology.getRequiredTownHallLevel())) {
                assertTrue(town.upgradeTo(town.getLevel().next().orElseThrow()));
            }
            technology.getPrerequisites().forEach(town.getTechnologyManager()::unlockTechnology);
            technology.getCost().forEach(town.getTreasury()::addResource);
            ProductionController production = new ProductionController(state);
            assertTrue(production.queueTechnology(technology), technology.name());
            technology.getCost().keySet().forEach(type -> assertEquals(0, town.getTreasury().getAmount(type)));
            assertFalse(production.queueTechnology(technology));
            for (int turn = 1; turn <= technology.getRequiredTurns(); turn++) {
                endTurnWithoutDisaster(state);
                assertEquals(turn == technology.getRequiredTurns(), town.getTechnologyManager().isUnlocked(technology));
            }
            assertFalse(production.queueTechnology(technology));
            if (technology == TechnologyType.DEFENSIVE_ARCHITECTURE) {
                assertEquals(350, town.getMaxHitPoints());
                assertEquals(30, town.getDefense());
            }
        }
    }

    @Test
    void phaseTwoTechnologyAndUpgradeCostsAreNotRebalanced() {
        assertEquals(Map.of(ResourceType.WOOD, 80), TechnologyType.SAILING.getCost());
        assertEquals(4, TechnologyType.SAILING.getRequiredTurns());
        assertEquals(Map.of(ResourceType.IRON, 40), TechnologyType.STEEL_TOOLS.getCost());
        assertEquals(3, TechnologyType.STEEL_TOOLS.getRequiredTurns());
        assertEquals(Map.of(ResourceType.STONE, 100), TechnologyType.DEFENSIVE_ARCHITECTURE.getCost());
        assertEquals(4, TechnologyType.DEFENSIVE_ARCHITECTURE.getRequiredTurns());
        assertEquals(Map.of(ResourceType.WOOD, 50, ResourceType.STONE, 50), TownHallLevel.SETTLEMENT.getUpgradeCost());
        assertEquals(Map.of(ResourceType.STONE, 100, ResourceType.IRON, 50), TownHallLevel.CAPITAL.getUpgradeCost());
    }

    private void endTurnWithoutDisaster(GameState state) {
        state.getClimateState().beginTurnProcessing(state.getCurrentTurn());
        new TurnController(state).endTurn();
    }
}
