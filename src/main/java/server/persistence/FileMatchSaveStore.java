package server.persistence;

import server.game.MatchId;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;

public final class FileMatchSaveStore implements MatchSaveStore {
    private static final int MAGIC = 0x43495633;
    private static final int FORMAT_VERSION = 1;
    private static final int MAXIMUM_PAYLOAD_BYTES = 128 * 1024 * 1024;
    private final Object fileMonitor = new Object();
    private final Path directory;

    public FileMatchSaveStore(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory").toAbsolutePath().normalize();
    }

    @Override
    public void save(MatchSaveData data) {
        MatchSaveData next = Objects.requireNonNull(data, "data");
        synchronized (fileMonitor) {
            Optional<MatchSaveData> current = loadUnlocked(next.matchId());
            if (current.isPresent() && current.orElseThrow().revision() >= next.revision()) return;
            try {
                Files.createDirectories(directory);
                Path target = file(next.matchId());
                Path temporary = Files.createTempFile(directory, next.matchId() + "-", ".tmp");
                try {
                    write(temporary, next);
                    replace(temporary, target);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            } catch (IOException exception) {
                throw new MatchPersistenceException("Could not save online match " + next.matchId(), exception);
            }
        }
    }

    @Override
    public Optional<MatchSaveData> load(MatchId matchId) {
        synchronized (fileMonitor) {
            return loadUnlocked(Objects.requireNonNull(matchId, "matchId"));
        }
    }

    private Optional<MatchSaveData> loadUnlocked(MatchId matchId) {
        Path source = file(matchId);
        if (!Files.exists(source)) return Optional.empty();
        try (DataInputStream input = new DataInputStream(Files.newInputStream(source))) {
            if (input.readInt() != MAGIC) throw new MatchPersistenceException("Invalid online save header");
            if (input.readInt() != FORMAT_VERSION) {
                throw new MatchPersistenceException("Unsupported online save version");
            }
            MatchId storedId = MatchId.parse(input.readUTF());
            long revision = input.readLong();
            int length = input.readInt();
            if (!storedId.equals(matchId) || length < 1 || length > MAXIMUM_PAYLOAD_BYTES) {
                throw new MatchPersistenceException("Online save metadata is invalid");
            }
            byte[] payload = input.readNBytes(length);
            if (payload.length != length || input.read() != -1) {
                throw new MatchPersistenceException("Online save payload is incomplete or has trailing data");
            }
            return Optional.of(new MatchSaveData(storedId, revision, payload));
        } catch (IOException | IllegalArgumentException exception) {
            throw new MatchPersistenceException("Could not load online match " + matchId, exception);
        }
    }

    private static void write(Path target, MatchSaveData data) throws IOException {
        byte[] payload = data.payload();
        if (payload.length > MAXIMUM_PAYLOAD_BYTES) {
            throw new MatchPersistenceException("Online save exceeds maximum size");
        }
        try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(target))) {
            output.writeInt(MAGIC);
            output.writeInt(FORMAT_VERSION);
            output.writeUTF(data.matchId().toString());
            output.writeLong(data.revision());
            output.writeInt(payload.length);
            output.write(payload);
        }
    }

    private static void replace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private Path file(MatchId matchId) {
        return directory.resolve(matchId + ".match");
    }
}
