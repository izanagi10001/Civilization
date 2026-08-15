package util;

import model.game.GameState;
import model.save.SaveEnvelope;
import model.save.SaveMetadata;
import model.save.SaveSlot;
import util.save.GameSaveService;
import util.save.GameStateValidator;
import util.save.LoadOperationResult;
import util.save.SaveOperationResult;
import util.save.SaveSlotInfo;
import util.save.SaveSlotStatus;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class GameSaveManager implements GameSaveService {
    private static final long MAX_SAVE_BYTES = 128L * 1024L * 1024L;
    private static final ObjectInputFilter INPUT_FILTER = ObjectInputFilter.Config.createFilter(
            "maxdepth=256;maxrefs=3000000;maxarray=2000000;maxbytes=" + MAX_SAVE_BYTES
                    + ";model.**;java.base/*;!*");

    private final Path storagePath;
    private final boolean directoryMode;
    private final Clock clock;
    private final GameStateValidator validator;
    private final Path legacyImportPath;

    public GameSaveManager(Path saveFile) {
        this(saveFile, false, Clock.systemUTC(), new GameStateValidator(), null);
    }

    private GameSaveManager(Path storagePath, boolean directoryMode, Clock clock, GameStateValidator validator,
                            Path legacyImportPath) {
        this.storagePath = Objects.requireNonNull(storagePath, "storagePath").toAbsolutePath().normalize();
        this.directoryMode = directoryMode;
        this.clock = Objects.requireNonNull(clock, "clock");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.legacyImportPath = legacyImportPath == null ? null : legacyImportPath.toAbsolutePath().normalize();
    }

    public static GameSaveManager createDefault() {
        return new GameSaveManager(defaultSaveDirectory(), true, Clock.systemUTC(),
                new GameStateValidator(), defaultSavePath());
    }

    public static GameSaveManager forDirectory(Path directory) {
        return forDirectory(directory, Clock.systemUTC());
    }

    public static GameSaveManager forDirectory(Path directory, Clock clock) {
        return new GameSaveManager(directory, true, clock, new GameStateValidator(), null);
    }

    public static Path defaultSavePath() {
        return Path.of(System.getProperty("user.home"), ".civilization6", "savegame.dat");
    }

    public static Path defaultSaveDirectory() {
        return Path.of(System.getProperty("user.home"), ".civilization6", "saves");
    }

    public boolean save(GameState state) {
        return saveToPath(resolveSlotPath(SaveSlot.MANUAL_ONE), SaveSlot.MANUAL_ONE, state).successful();
    }

    @Override
    public SaveOperationResult save(SaveSlot slot, GameState state) {
        Objects.requireNonNull(slot, "slot");
        return saveToPath(resolveSlotPath(slot), slot, state);
    }

    public Optional<GameState> load() {
        return loadFromPath(resolveReadPath(SaveSlot.MANUAL_ONE), SaveSlot.MANUAL_ONE, false).getGameState();
    }

    public LoadOperationResult load(SaveSlot slot) {
        Objects.requireNonNull(slot, "slot");
        return loadFromPath(resolveReadPath(slot), slot, false);
    }

    public LoadOperationResult loadBackup(SaveSlot slot) {
        Objects.requireNonNull(slot, "slot");
        return loadFromPath(backupPath(resolveReadPath(slot)), slot, true);
    }

    public boolean hasSave() {
        return inspect(SaveSlot.MANUAL_ONE).canLoad();
    }

    public boolean hasSave(SaveSlot slot) {
        return inspect(slot).canLoad();
    }

    public boolean hasAnySave() {
        return Arrays.stream(SaveSlot.values()).anyMatch(slot -> inspect(slot).status() != SaveSlotStatus.EMPTY);
    }

    public List<SaveSlotInfo> listSlots() {
        return Arrays.stream(SaveSlot.values()).map(this::inspect).toList();
    }

    public SaveSlotInfo inspect(SaveSlot slot) {
        Objects.requireNonNull(slot, "slot");
        Path target = resolveReadPath(slot);
        if (!Files.isRegularFile(target)) {
            return new SaveSlotInfo(slot, SaveSlotStatus.EMPTY, null, "Empty slot", backupIsValid(slot, target));
        }
        try {
            DecodedSave decoded = readAndValidate(target, slot);
            String message = decoded.legacyFormat() ? "Legacy save is ready to migrate" : "Ready to load";
            return new SaveSlotInfo(slot, SaveSlotStatus.AVAILABLE, decoded.envelope().metadata(), message,
                    backupIsValid(slot, target));
        } catch (IncompatibleSaveException exception) {
            return new SaveSlotInfo(slot, SaveSlotStatus.INCOMPATIBLE, null, exception.getMessage(),
                    backupIsValid(slot, target));
        } catch (IOException | ClassNotFoundException | RuntimeException exception) {
            return new SaveSlotInfo(slot, SaveSlotStatus.CORRUPTED, null, safeMessage(exception),
                    backupIsValid(slot, target));
        }
    }

    public boolean delete(SaveSlot slot) {
        Objects.requireNonNull(slot, "slot");
        Path target = resolveReadPath(slot);
        try {
            boolean deleted = Files.deleteIfExists(target);
            deleted |= Files.deleteIfExists(backupPath(target));
            Files.deleteIfExists(temporaryPath(target));
            return deleted;
        } catch (IOException exception) {
            return false;
        }
    }

    public Path getPath(SaveSlot slot) {
        return resolveSlotPath(Objects.requireNonNull(slot, "slot"));
    }

    private SaveOperationResult saveToPath(Path target, SaveSlot slot, GameState state) {
        Objects.requireNonNull(state, "state");
        try {
            validator.requireValid(state);
            SaveMetadata metadata = createMetadata(slot, state, clock.instant());
            SaveEnvelope envelope = new SaveEnvelope(SaveEnvelope.CURRENT_FORMAT_VERSION, metadata, state);
            writeAtomically(target, slot, envelope);
            return SaveOperationResult.success(metadata);
        } catch (IOException | RuntimeException exception) {
            tryDelete(temporaryPath(target));
            return SaveOperationResult.failure(safeMessage(exception));
        }
    }

    private LoadOperationResult loadFromPath(Path target, SaveSlot slot, boolean backup) {
        SaveSlotInfo info = inspect(slot);
        if (!Files.isRegularFile(target)) {
            return LoadOperationResult.failure(backup ? "No healthy backup is available" : "Save slot is empty", info);
        }
        try {
            DecodedSave decoded = readAndValidate(target, slot);
            return LoadOperationResult.success(decoded.envelope().gameState(), info, backup);
        } catch (IncompatibleSaveException exception) {
            return LoadOperationResult.failure(exception.getMessage(), info);
        } catch (IOException | ClassNotFoundException | RuntimeException exception) {
            return LoadOperationResult.failure(safeMessage(exception), info);
        }
    }

    private void writeAtomically(Path target, SaveSlot slot, SaveEnvelope envelope) throws IOException {
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path temporary = temporaryPath(target);
        Path backup = backupPath(target);
        Path backupTemporary = backup.resolveSibling(backup.getFileName() + ".tmp");
        tryDelete(temporary);
        tryDelete(backupTemporary);
        writeEnvelope(temporary, envelope);
        try {
            readAndValidate(temporary, slot);
        } catch (ClassNotFoundException exception) {
            throw new IOException("Written save could not be verified", exception);
        }
        if (Files.isRegularFile(target) && isValidSave(target, slot)) {
            Files.copy(target, backupTemporary, StandardCopyOption.REPLACE_EXISTING);
            moveIntoPlace(backupTemporary, backup);
        }
        moveIntoPlace(temporary, target);
        try {
            readAndValidate(target, slot);
        } catch (IOException | ClassNotFoundException | RuntimeException exception) {
            restoreBackup(target, backup);
            throw new IOException("Saved file failed final validation", exception);
        }
    }

    private void writeEnvelope(Path target, SaveEnvelope envelope) throws IOException {
        try (FileOutputStream fileOutput = new FileOutputStream(target.toFile());
             BufferedOutputStream bufferedOutput = new BufferedOutputStream(fileOutput);
             ObjectOutputStream output = new ObjectOutputStream(bufferedOutput)) {
            output.writeObject(envelope);
            output.flush();
            bufferedOutput.flush();
            fileOutput.getFD().sync();
        }
    }

    private DecodedSave readAndValidate(Path source, SaveSlot expectedSlot)
            throws IOException, ClassNotFoundException {
        if (Files.size(source) > MAX_SAVE_BYTES) throw new IOException("Save file is too large");
        Object value;
        try (ObjectInputStream input = new ObjectInputStream(
                new BufferedInputStream(Files.newInputStream(source)))) {
            input.setObjectInputFilter(INPUT_FILTER);
            value = input.readObject();
        }
        DecodedSave decoded = decode(value, expectedSlot, source);
        validateEnvelope(decoded.envelope(), expectedSlot);
        validator.requireValid(decoded.envelope().gameState());
        return decoded;
    }

    private DecodedSave decode(Object value, SaveSlot expectedSlot, Path source) throws IOException {
        if (value instanceof SaveEnvelope envelope) {
            if (envelope.formatVersion() > SaveEnvelope.CURRENT_FORMAT_VERSION) {
                throw new IncompatibleSaveException("Save version " + envelope.formatVersion()
                        + " is newer than supported version " + SaveEnvelope.CURRENT_FORMAT_VERSION);
            }
            if (envelope.formatVersion() < SaveEnvelope.CURRENT_FORMAT_VERSION) {
                throw new IncompatibleSaveException("Save version " + envelope.formatVersion()
                        + " has no registered migration");
            }
            return new DecodedSave(envelope, false);
        }
        if (value instanceof GameState legacyState) {
            Instant savedAt = Files.getLastModifiedTime(source).toInstant();
            SaveMetadata metadata = createMetadata(expectedSlot, legacyState, savedAt);
            return new DecodedSave(new SaveEnvelope(SaveEnvelope.CURRENT_FORMAT_VERSION, metadata, legacyState), true);
        }
        throw new IOException("File does not contain a supported game save");
    }

    private void validateEnvelope(SaveEnvelope envelope, SaveSlot expectedSlot) throws IOException {
        SaveMetadata metadata = envelope.metadata();
        GameState state = envelope.gameState();
        if (metadata.slot() != expectedSlot) throw new IOException("Save slot metadata does not match its file");
        if (!metadata.gameIdentifier().equals(state.getPlayerId().toString())) {
            throw new IOException("Game identifier does not match the saved state");
        }
        if (metadata.turn() != state.getCurrentTurn()
                || metadata.season() != state.getClimateState().getSeason()
                || metadata.townHallLevel() != state.getPlayerTownHall().getLevel()
                || metadata.initialRandomSeed() != state.getRandomSource().getInitialSeed()
                || metadata.randomState() != state.getRandomSource().getState()) {
            throw new IOException("Save metadata does not match the saved state");
        }
    }

    private SaveMetadata createMetadata(SaveSlot slot, GameState state, Instant savedAt) {
        String summary = "Turn " + state.getCurrentTurn()
                + " · " + state.getClimateState().getSeason().getDisplayName()
                + " · " + state.getPlayerTownHall().getLevel().getDisplayName()
                + " · " + state.getPlayerUnits().size() + " units"
                + " · " + state.getKnownTribes().size() + " known tribes";
        return new SaveMetadata(
                SaveEnvelope.CURRENT_FORMAT_VERSION,
                slot,
                state.getPlayerId().toString(),
                state.getCurrentTurn(),
                state.getClimateState().getSeason(),
                savedAt,
                state.getPlayerTownHall().getLevel(),
                summary,
                state.getRandomSource().getInitialSeed(),
                state.getRandomSource().getState()
        );
    }

    private boolean backupIsValid(SaveSlot slot, Path target) {
        return isValidSave(backupPath(target), slot);
    }

    private boolean isValidSave(Path path, SaveSlot slot) {
        if (!Files.isRegularFile(path)) return false;
        try {
            readAndValidate(path, slot);
            return true;
        } catch (IOException | ClassNotFoundException | RuntimeException exception) {
            return false;
        }
    }

    private void restoreBackup(Path target, Path backup) {
        try {
            if (Files.isRegularFile(backup)) Files.copy(backup, target, StandardCopyOption.REPLACE_EXISTING);
            else Files.deleteIfExists(target);
        } catch (IOException ignored) {
        }
    }

    private Path resolveSlotPath(SaveSlot slot) {
        if (directoryMode) return storagePath.resolve(slot.getFileName());
        if (slot == SaveSlot.MANUAL_ONE) return storagePath;
        Path parent = storagePath.getParent();
        Path sibling = Path.of(slot.getFileName());
        return parent == null ? sibling.toAbsolutePath().normalize() : parent.resolve(sibling);
    }

    private Path resolveReadPath(SaveSlot slot) {
        Path primary = resolveSlotPath(slot);
        if (Files.isRegularFile(primary) || slot != SaveSlot.MANUAL_ONE || legacyImportPath == null) return primary;
        return Files.isRegularFile(legacyImportPath) ? legacyImportPath : primary;
    }

    private Path temporaryPath(Path target) {
        return target.resolveSibling(target.getFileName() + ".tmp");
    }

    private Path backupPath(Path target) {
        return target.resolveSibling(target.getFileName() + ".bak");
    }

    private void moveIntoPlace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveFailure) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void tryDelete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private String safeMessage(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message;
    }

    private record DecodedSave(SaveEnvelope envelope, boolean legacyFormat) {
    }

    private static final class IncompatibleSaveException extends IOException {
        private IncompatibleSaveException(String message) {
            super(message);
        }
    }
}
