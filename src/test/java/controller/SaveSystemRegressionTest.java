package controller;

import controller.turn.TurnContext;
import controller.turn.TurnEventBus;
import controller.turn.TurnEventBusFactory;
import controller.turn.TurnPhase;
import controller.turn.system.AutosaveSystem;
import controller.turn.system.BuildingEconomySystem;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.notification.NotificationType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.save.SaveEnvelope;
import model.save.SaveMetadata;
import model.save.SaveSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;
import util.save.SaveSlotStatus;

import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveSystemRegressionTest {
    private static final Instant FIXED_TIME = Instant.parse("2026-08-15T12:30:00Z");

    @Test
    void townHallProducesFoodAndWoodThroughTheEconomySystem() {
        GameState state = fixture(91L);

        new BuildingEconomySystem().onTurnEvent(new TurnContext(state, 1));

        assertEquals(1, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(1, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
    }

    @Test
    void threeManualSlotsAndAutosaveRemainIndependent(@TempDir Path directory) {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(92L);

        assertTrue(manager.save(SaveSlot.MANUAL_ONE, state).successful());
        state.advanceTurn();
        assertTrue(manager.save(SaveSlot.MANUAL_TWO, state).successful());
        state.advanceTurn();
        assertTrue(manager.save(SaveSlot.MANUAL_THREE, state).successful());
        state.advanceTurn();
        assertTrue(manager.save(SaveSlot.AUTOSAVE, state).successful());

        assertEquals(1, manager.load(SaveSlot.MANUAL_ONE).getGameState().orElseThrow().getCurrentTurn());
        assertEquals(2, manager.load(SaveSlot.MANUAL_TWO).getGameState().orElseThrow().getCurrentTurn());
        assertEquals(3, manager.load(SaveSlot.MANUAL_THREE).getGameState().orElseThrow().getCurrentTurn());
        assertEquals(4, manager.load(SaveSlot.AUTOSAVE).getGameState().orElseThrow().getCurrentTurn());
        assertEquals(FIXED_TIME, manager.inspect(SaveSlot.MANUAL_ONE).getMetadata().orElseThrow().savedAt());
    }

    @Test
    void overwritingKeepsThePreviousHealthySaveAsBackup(@TempDir Path directory) {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(93L);
        assertTrue(manager.save(SaveSlot.MANUAL_ONE, state).successful());
        state.advanceTurn();

        assertTrue(manager.save(SaveSlot.MANUAL_ONE, state).successful());

        assertEquals(2, manager.load(SaveSlot.MANUAL_ONE).getGameState().orElseThrow().getCurrentTurn());
        assertTrue(manager.inspect(SaveSlot.MANUAL_ONE).backupAvailable());
        assertEquals(1, manager.loadBackup(SaveSlot.MANUAL_ONE).getGameState().orElseThrow().getCurrentTurn());
    }

    @Test
    void corruptedPrimaryCanBeRejectedAndRecoveredFromBackup(@TempDir Path directory) throws Exception {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(94L);
        assertTrue(manager.save(SaveSlot.AUTOSAVE, state).successful());
        state.advanceTurn();
        assertTrue(manager.save(SaveSlot.AUTOSAVE, state).successful());
        Files.write(manager.getPath(SaveSlot.AUTOSAVE), new byte[]{1, 2, 3, 4});

        assertEquals(SaveSlotStatus.CORRUPTED, manager.inspect(SaveSlot.AUTOSAVE).status());
        assertFalse(manager.load(SaveSlot.AUTOSAVE).successful());
        assertEquals(1, manager.loadBackup(SaveSlot.AUTOSAVE).getGameState().orElseThrow().getCurrentTurn());
        assertTrue(manager.delete(SaveSlot.AUTOSAVE));
        assertEquals(SaveSlotStatus.EMPTY, manager.inspect(SaveSlot.AUTOSAVE).status());
    }

    @Test
    void invalidStateCannotReplaceTheLastHealthySave(@TempDir Path directory) {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(95L);
        assertTrue(manager.save(SaveSlot.MANUAL_ONE, state).successful());
        state.getPlayerTownHall().getCurrentHex().setBuilding(null);

        assertFalse(manager.save(SaveSlot.MANUAL_ONE, state).successful());

        GameState loaded = manager.load(SaveSlot.MANUAL_ONE).getGameState().orElseThrow();
        assertEquals(1, loaded.getCurrentTurn());
        assertSame(loaded.getPlayerTownHall(), loaded.getPlayerTownHall().getCurrentHex().getBuilding());
    }

    @Test
    void autosaveRunsAfterEverySuccessfulTurnPhase(@TempDir Path directory) {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(96L);
        TurnEventBus eventBus = TurnEventBusFactory.createDefault();
        eventBus.subscribe(TurnPhase.AUTOSAVE, new AutosaveSystem(manager));

        new TurnController(state, eventBus).endTurn();

        GameState loaded = manager.load(SaveSlot.AUTOSAVE).getGameState().orElseThrow();
        assertEquals(2, loaded.getCurrentTurn());
        assertEquals(1, loaded.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(1, loaded.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
    }

    @Test
    void autosaveFailureDoesNotAbortTheTurn(@TempDir Path directory) {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(97L);
        state.getPlayerTownHall().getCurrentHex().setBuilding(null);
        TurnEventBus eventBus = TurnEventBusFactory.createDefault();
        eventBus.subscribe(TurnPhase.AUTOSAVE, new AutosaveSystem(manager));

        new TurnController(state, eventBus).endTurn();

        assertEquals(2, state.getCurrentTurn());
        assertEquals(SaveSlotStatus.EMPTY, manager.inspect(SaveSlot.AUTOSAVE).status());
        assertTrue(state.getNotificationCenter().getNotificationsForTurn(1).stream()
                .anyMatch(notification -> notification.type() == NotificationType.SAVE_FAILED));
    }

    @Test
    void loadingTheSameSaveRepeatedlyPreservesDeterministicRandomState(@TempDir Path directory) {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(98L);
        state.getRandomSource().nextLong();
        state.getRandomSource().nextInt(100);
        assertTrue(manager.save(SaveSlot.MANUAL_TWO, state).successful());

        GameState first = manager.load(SaveSlot.MANUAL_TWO).getGameState().orElseThrow();
        GameState second = manager.load(SaveSlot.MANUAL_TWO).getGameState().orElseThrow();
        List<Long> firstSequence = new ArrayList<>();
        List<Long> secondSequence = new ArrayList<>();
        for (int index = 0; index < 20; index++) {
            firstSequence.add(first.getRandomSource().nextLong());
            secondSequence.add(second.getRandomSource().nextLong());
        }

        assertEquals(firstSequence, secondSequence);
    }

    @Test
    void rawLegacyGameStateIsMigratedInMemory(@TempDir Path directory) throws Exception {
        Path legacyFile = directory.resolve("legacy-save.dat");
        GameState state = fixture(99L);
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(legacyFile))) {
            output.writeObject(state);
        }
        GameSaveManager manager = new GameSaveManager(legacyFile);

        assertEquals(SaveSlotStatus.AVAILABLE, manager.inspect(SaveSlot.MANUAL_ONE).status());
        assertTrue(manager.inspect(SaveSlot.MANUAL_ONE).message().contains("Legacy"));
        assertEquals(99L, manager.load().orElseThrow().getSeed());
    }

    @Test
    void newerSaveVersionIsReportedWithoutCrashing(@TempDir Path directory) throws Exception {
        GameSaveManager manager = manager(directory);
        GameState state = fixture(100L);
        int futureVersion = SaveEnvelope.CURRENT_FORMAT_VERSION + 1;
        SaveMetadata metadata = new SaveMetadata(
                futureVersion,
                SaveSlot.MANUAL_THREE,
                state.getPlayerId().toString(),
                state.getCurrentTurn(),
                state.getClimateState().getSeason(),
                FIXED_TIME,
                state.getPlayerTownHall().getLevel(),
                "Future save",
                state.getRandomSource().getInitialSeed(),
                state.getRandomSource().getState()
        );
        Files.createDirectories(manager.getPath(SaveSlot.MANUAL_THREE).getParent());
        try (ObjectOutputStream output = new ObjectOutputStream(
                Files.newOutputStream(manager.getPath(SaveSlot.MANUAL_THREE)))) {
            output.writeObject(new SaveEnvelope(futureVersion, metadata, state));
        }

        assertEquals(SaveSlotStatus.INCOMPATIBLE, manager.inspect(SaveSlot.MANUAL_THREE).status());
        assertFalse(manager.load(SaveSlot.MANUAL_THREE).successful());
    }

    private GameSaveManager manager(Path directory) {
        return GameSaveManager.forDirectory(directory, Clock.fixed(FIXED_TIME, ZoneOffset.UTC));
    }

    private GameState fixture(long seed) {
        OwnerId playerId = OwnerId.create();
        Hex townHex = new Hex(0, 0, 500, TerrainType.PLAINS, null);
        GameMap map = new GameMap(new Hex[][]{{townHex}});
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        townHex.setInsideBorder(true);
        return new GameState(map, playerId, new DeterministicRandom(seed), townHall, List.of());
    }
}
