package model.save;

import model.game.GameState;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record SaveEnvelope(int formatVersion, SaveMetadata metadata, GameState gameState)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int CURRENT_FORMAT_VERSION = 1;

    public SaveEnvelope {
        if (formatVersion <= 0) throw new IllegalArgumentException("formatVersion");
        Objects.requireNonNull(metadata, "metadata");
        Objects.requireNonNull(gameState, "gameState");
        if (metadata.formatVersion() != formatVersion) {
            throw new IllegalArgumentException("Metadata version does not match envelope version");
        }
    }
}
