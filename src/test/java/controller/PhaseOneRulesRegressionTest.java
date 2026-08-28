package controller;

import controller.movement.MovementAvailability;
import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.turn.TurnContext;
import controller.turn.system.ProductionProgressSystem;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.notification.NotificationType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.units.BorderExpander;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhaseOneRulesRegressionTest {
    @Test
    void newGameStartsWithDocumentedFiveUnitsAndCanProduceBorderExpander() {
        GameState state = new GameInitializer().setupNewGame(8_101L);

        assertEquals(5, state.getPlayerUnits().size());
        assertEquals(2, count(state, Builder.class));
        assertEquals(2, count(state, Worker.class));
        assertEquals(1, count(state, Explorer.class));
        assertEquals(0, count(state, BorderExpander.class));

        ProductionController productionController = new ProductionController(state);
        assertTrue(productionController.getUnitAvailability(UnitType.BORDER_EXPANDER).available());
        assertTrue(productionController.queueUnit(UnitType.BORDER_EXPANDER));
        ProductionProgressSystem progressSystem = new ProductionProgressSystem();
        for (int turn = 1; turn <= UnitType.BORDER_EXPANDER.getRequiredTurns(); turn++) {
            progressSystem.onTurnEvent(new TurnContext(state, turn));
        }

        assertEquals(1, count(state, BorderExpander.class));
    }

    @Test
    void builderCanEnterDiscoveredForestForTwoActionPoints() {
        MovementFixture fixture = movementFixture(false);

        MovementAvailability availability = fixture.controller()
                .getMovementAvailability(fixture.builder(), fixture.forest());

        assertTrue(availability.available());
        assertEquals(2, availability.actionPointCost());
        assertTrue(fixture.controller().moveUnit(fixture.builder(), fixture.forest()));
        assertEquals(fixture.builder().getMaxActionPoints() - 2, fixture.builder().getActionPoints());
        assertEquals(fixture.forest(), fixture.builder().getCurrentHex());
    }

    @Test
    void builderReceivesExactExplanationWhenRiverMakesForestTooExpensive() {
        MovementFixture fixture = movementFixture(true);
        fixture.builder().decreaseActionPoints(fixture.builder().getMaxActionPoints() - 2);

        MovementAvailability availability = fixture.controller()
                .getMovementAvailability(fixture.builder(), fixture.forest());

        assertFalse(availability.available());
        assertTrue(availability.message().contains("needs 3 Action Points"));
        assertTrue(availability.message().contains("river +1"));
        assertTrue(availability.message().contains("has 2"));
    }

    @Test
    void foodShortageEntersStarvationAndHalvesUnitActionPoints() {
        GameState state = starvationFixture();

        new TurnController(state).endTurn();

        assertTrue(state.getFoodSecurityState().isStarving());
        assertEquals(1, state.getFoodSecurityState().getFoodDeficit());
        assertEquals(state.getPlayerUnits().get(0).getMaxActionPoints() / 2, state.getPlayerUnits().get(0).getActionPoints());
        assertEquals(state.getPlayerUnits().get(1).getMaxActionPoints() / 2, state.getPlayerUnits().get(1).getActionPoints());
        assertEquals(0, state.getResourceFlowReport().getNetChange(ResourceType.FOOD));
        assertEquals(1, state.getResourceFlowReport().getNetChange(ResourceType.WOOD));
        assertTrue(state.getNotificationCenter().getNotifications().stream()
                .anyMatch(notification -> notification.type() == NotificationType.RESOURCE_CRISIS));
    }

    @Test
    void payingFullFoodUpkeepEndsStarvationOnFollowingTurn() {
        GameState state = starvationFixture();
        TurnController controller = new TurnController(state);
        controller.endTurn();
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.FOOD, 10);

        controller.endTurn();

        assertFalse(state.getFoodSecurityState().isStarving());
        assertEquals(0, state.getFoodSecurityState().getFoodDeficit());
        assertEquals(state.getPlayerUnits().get(0).getMaxActionPoints(), state.getPlayerUnits().get(0).getActionPoints());
        assertEquals(state.getPlayerUnits().get(1).getMaxActionPoints(), state.getPlayerUnits().get(1).getActionPoints());
        long transitions = state.getNotificationCenter().getNotifications().stream()
                .filter(notification -> notification.type() == NotificationType.RESOURCE_CRISIS)
                .count();
        assertEquals(2, transitions);
    }

    @Test
    void starvationAndResourceFlowSurviveSaveAndLoad(@TempDir Path directory) {
        GameState state = starvationFixture();
        new TurnController(state).endTurn();
        GameSaveManager saveManager = new GameSaveManager(directory.resolve("phase-one-state.dat"));

        assertTrue(saveManager.save(state));
        GameState loaded = saveManager.load().orElseThrow();

        assertTrue(loaded.getFoodSecurityState().isStarving());
        assertEquals(1, loaded.getFoodSecurityState().getFoodDeficit());
        assertEquals(state.getResourceFlowReport(), loaded.getResourceFlowReport());
    }

    private int count(GameState state, Class<?> unitType) {
        return (int) state.getPlayerUnits().stream().filter(unitType::isInstance).count();
    }

    private MovementFixture movementFixture(boolean river) {
        OwnerId ownerId = OwnerId.create();
        Hex origin = new Hex(0, 0, 0, TerrainType.PLAINS, ResourceType.NONE);
        Hex forest = new Hex(0, 1, 100, TerrainType.FOREST, ResourceType.WOOD);
        origin.setDiscovered(true);
        forest.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{origin, forest}});
        map.getEdge(origin, forest).orElseThrow().setRiver(river);
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(origin));
        Builder builder = new Builder(ownerId, origin);
        GameState state = new GameState(map, ownerId, new DeterministicRandom(8_102L), townHall,
                List.of(builder));
        return new MovementFixture(builder, forest, new MovementController(state));
    }

    private GameState starvationFixture() {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = new Hex(0, 0, 0, TerrainType.PLAINS, ResourceType.NONE);
        Hex unitHex = new Hex(0, 1, 0, TerrainType.PLAINS, ResourceType.NONE);
        townHex.setDiscovered(true);
        unitHex.setDiscovered(true);
        GameMap map = new GameMap(new Hex[][]{{townHex, unitHex}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Explorer first = new Explorer(ownerId, unitHex);
        Explorer second = new Explorer(ownerId, unitHex);
        return new GameState(map, ownerId, new DeterministicRandom(8_103L), townHall,
                List.of(first, second));
    }

    private record MovementFixture(Builder builder, Hex forest, MovementController controller) {
    }
}
