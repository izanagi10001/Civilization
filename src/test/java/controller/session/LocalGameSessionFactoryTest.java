package controller.session;

import controller.turn.TurnPhase;
import controller.turn.TurnPhaseExecutionException;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.notification.NotificationType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.save.SaveSlot;
import model.scenario.EvaluationScenario;
import model.units.Builder;
import model.units.UnitType;
import org.junit.jupiter.api.Test;
import util.save.GameSaveService;
import util.save.SaveOperationResult;

import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ByteArrayInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalGameSessionFactoryTest {
    @Test
    void resumeDoesNotGenerateMapsSaveAdvanceTimeOrConsumeRandomness() throws Exception {
        GameState state = state(42L);
        byte[] before = serialize(state);
        LocalGameSessionFactory factory = new LocalGameSessionFactory(
                (slot, saved) -> { throw new AssertionError("Resume must not save"); },
                () -> { throw new AssertionError("Resume must not generate a game"); },
                scenario -> { throw new AssertionError("Resume must not generate a scenario"); });

        LocalGameSession session = factory.resume(state);

        assertSame(state, session.state());
        assertArrayEquals(before, serialize(session.state()));
    }

    @Test
    void newGamesAndScenariosUseTheirInjectedFactoriesOnly() {
        GameState normalGame = state(11L);
        GameState scenarioGame = state(22L);
        AtomicInteger newGameCalls = new AtomicInteger();
        AtomicReference<EvaluationScenario> selectedScenario = new AtomicReference<>();
        LocalGameSessionFactory factory = new LocalGameSessionFactory(successfulSaves(), () -> {
            newGameCalls.incrementAndGet();
            return normalGame;
        }, scenario -> {
            selectedScenario.set(scenario);
            return scenarioGame;
        });

        assertSame(normalGame, factory.newGame().state());
        assertSame(scenarioGame, factory.newScenario(EvaluationScenario.COMBAT_COMMAND).state());
        assertEquals(1, newGameCalls.get());
        assertEquals(EvaluationScenario.COMBAT_COMMAND, selectedScenario.get());
    }

    @Test
    void eachTurnAutosavesOnceAfterTheTurnHasAdvanced() {
        GameState state = state(42L);
        List<Integer> savedTurns = new ArrayList<>();
        LocalGameSession session = new LocalGameSessionFactory((slot, saved) -> {
            assertEquals(SaveSlot.AUTOSAVE, slot);
            assertSame(state, saved);
            savedTurns.add(saved.getCurrentTurn());
            return SaveOperationResult.success(null);
        }).resume(state);

        session.turns().endTurn();
        session.turns().endTurn();

        assertEquals(List.of(2, 3), savedTurns);
        assertEquals(3, state.getCurrentTurn());
    }

    @Test
    void replacingASessionDoesNotDuplicateItsAutosaveListener() {
        GameState state = state(42L);
        AtomicInteger saves = new AtomicInteger();
        LocalGameSessionFactory factory = new LocalGameSessionFactory((slot, saved) -> {
            saves.incrementAndGet();
            return SaveOperationResult.success(null);
        });
        LocalGameSession previous = factory.resume(state);
        LocalGameSession resumed = factory.resume(state);

        assertNotSame(previous.turns().getEventBus(), resumed.turns().getEventBus());
        resumed.turns().endTurn();

        assertEquals(1, saves.get());
        assertEquals(2, state.getCurrentTurn());
    }

    @Test
    void separateSessionsDoNotShareStateOrControllers() throws Exception {
        LocalGameSessionFactory factory = new LocalGameSessionFactory(successfulSaves());
        LocalGameSession first = factory.resume(state(42L));
        LocalGameSession second = factory.resume(state(42L));
        byte[] secondBefore = serialize(second.state());

        assertNotSame(first.movement(), second.movement());
        assertNotSame(first.production(), second.production());
        assertNotSame(first.trade(), second.trade());
        assertSame(first.production(), first.production());
        assertTrue(first.production().queueUnit(UnitType.WORKER));
        first.turns().endTurn();

        assertArrayEquals(secondBefore, serialize(second.state()));
        assertNotNull(first.building());
        assertNotNull(first.workers());
        assertNotNull(first.borders());
        assertNotNull(first.combat());
        assertNotNull(first.tribes());
        assertNotNull(first.infrastructure());
    }

    @Test
    void failedTurnDoesNotReachAutosaveOrAdvanceTime() {
        AtomicInteger saves = new AtomicInteger();
        LocalGameSession session = new LocalGameSessionFactory((slot, saved) -> {
            saves.incrementAndGet();
            return SaveOperationResult.success(null);
        }).resume(state(42L));
        session.turns().getEventBus().subscribe(TurnPhase.PAY_UNIT_UPKEEP, Integer.MIN_VALUE,
                context -> { throw new IllegalStateException("Expected test failure"); });

        assertThrows(TurnPhaseExecutionException.class, session.turns()::endTurn);

        assertEquals(0, saves.get());
        assertEquals(1, session.state().getCurrentTurn());
    }

    @Test
    void autosaveFailureRemainsVisibleAsANotification() {
        LocalGameSession session = new LocalGameSessionFactory(
                (slot, saved) -> SaveOperationResult.failure("Storage unavailable")).resume(state(42L));

        session.turns().endTurn();

        assertEquals(2, session.state().getCurrentTurn());
        assertTrue(session.state().getNotificationCenter().getNotificationsForTurn(1).stream()
                .anyMatch(notification -> notification.type() == NotificationType.SAVE_FAILED
                        && notification.message().contains("Storage unavailable")));
    }

    @Test
    void serializedStateCanBeReattachedWithoutSerializingSessionServices() throws Exception {
        LocalGameSessionFactory factory = new LocalGameSessionFactory(successfulSaves());
        LocalGameSession session = factory.resume(state(42L));
        assertTrue(session.production().queueUnit(UnitType.WORKER));
        byte[] saved = serialize(session.state());
        GameState loaded;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(saved))) {
            loaded = (GameState) input.readObject();
        }

        LocalGameSession resumed = factory.resume(loaded);

        assertNotSame(session.state(), resumed.state());
        assertArrayEquals(saved, serialize(resumed.state()));
        assertTrue(resumed.production().cancelActiveCommand());
        assertFalse(resumed.state().getPlayerTownHall().getProductionQueue().getActiveCommand().isPresent());
        assertTrue(session.state().getPlayerTownHall().getProductionQueue().getActiveCommand().isPresent());
    }

    @Test
    void rejectsMissingSessionDependencies() {
        assertThrows(NullPointerException.class, () -> new LocalGameSessionFactory(null));
        LocalGameSessionFactory factory = new LocalGameSessionFactory(successfulSaves());
        assertThrows(NullPointerException.class, () -> factory.resume(null));
        assertThrows(NullPointerException.class, () -> factory.newScenario(null));
        assertThrows(NullPointerException.class,
                () -> new LocalGameSessionFactory(successfulSaves(), () -> null, ignored -> null).newGame());
    }

    private static GameSaveService successfulSaves() {
        return (slot, state) -> SaveOperationResult.success(null);
    }

    private static GameState state(long seed) {
        Hex[][] grid = new Hex[3][3];
        for (int row = 0; row < grid.length; row++) {
            for (int column = 0; column < grid[row].length; column++) {
                grid[row][column] = new Hex(row, column, 0, TerrainType.PLAINS, null);
                grid[row][column].setDiscovered(true);
                grid[row][column].setInsideBorder(true);
            }
        }
        OwnerId player = OwnerId.create();
        TownHall town = new TownHall(player, 100, 10);
        assertTrue(town.placeOn(grid[1][1]));
        town.getTreasury().addResource(ResourceType.FOOD, 50);
        town.getTreasury().addResource(ResourceType.WOOD, 50);
        Builder builder = new Builder(player, grid[1][0]);
        return new GameState(new GameMap(grid), player, new DeterministicRandom(seed), town, List.of(builder));
    }

    private static byte[] serialize(GameState state) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(state);
        }
        return bytes.toByteArray();
    }
}
