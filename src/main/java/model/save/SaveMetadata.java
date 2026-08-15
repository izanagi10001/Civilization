package model.save;

import model.buildings.TownHallLevel;
import model.climate.Season;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

public record SaveMetadata(
        int formatVersion,
        SaveSlot slot,
        String gameIdentifier,
        int turn,
        Season season,
        Instant savedAt,
        TownHallLevel townHallLevel,
        String summary,
        long initialRandomSeed,
        long randomState
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public SaveMetadata {
        if (formatVersion <= 0) throw new IllegalArgumentException("formatVersion");
        Objects.requireNonNull(slot, "slot");
        if (gameIdentifier == null || gameIdentifier.isBlank()) throw new IllegalArgumentException("gameIdentifier");
        if (turn <= 0) throw new IllegalArgumentException("turn");
        Objects.requireNonNull(season, "season");
        Objects.requireNonNull(savedAt, "savedAt");
        Objects.requireNonNull(townHallLevel, "townHallLevel");
        if (summary == null || summary.isBlank()) throw new IllegalArgumentException("summary");
    }
}
