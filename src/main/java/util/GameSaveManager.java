package util;

import model.game.GameState;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;

/** Persists game state atomically to an injected path. */
public final class GameSaveManager {
    private final Path saveFile;

    public GameSaveManager(Path saveFile) {
        this.saveFile = Objects.requireNonNull(saveFile, "saveFile").toAbsolutePath().normalize();
    }

    public static Path defaultSavePath() {
        return Path.of(System.getProperty("user.home"), ".civilization6", "savegame.dat");
    }

    public boolean save(GameState state) {
        Objects.requireNonNull(state, "state");
        Path temporaryFile = saveFile.resolveSibling(saveFile.getFileName() + ".tmp");
        try {
            if (saveFile.getParent() != null) Files.createDirectories(saveFile.getParent());
            try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(temporaryFile))) {
                output.writeObject(state);
            }
            moveIntoPlace(temporaryFile);
            return true;
        } catch (IOException exception) {
            tryDelete(temporaryFile);
            exception.printStackTrace();
            return false;
        }
    }

    public Optional<GameState> load() {
        if (!hasSave()) return Optional.empty();
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(saveFile))) {
            Object value = input.readObject();
            return value instanceof GameState state ? Optional.of(state) : Optional.empty();
        } catch (IOException | ClassNotFoundException exception) {
            exception.printStackTrace();
            return Optional.empty();
        }
    }

    public boolean hasSave() {
        return Files.isRegularFile(saveFile);
    }

    private void moveIntoPlace(Path temporaryFile) throws IOException {
        try {
            Files.move(temporaryFile, saveFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveFailure) {
            Files.move(temporaryFile, saveFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void tryDelete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // The original save remains untouched; a stale temporary file is harmless.
        }
    }
}
