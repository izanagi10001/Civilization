package model.climate;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record TerrainBlockage(MapPosition position, DisasterType cause,
                               int blockedThroughTurn) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public TerrainBlockage {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(cause, "cause");
        if (blockedThroughTurn <= 0) throw new IllegalArgumentException("blockedThroughTurn");
    }

    public boolean isActiveAt(int turn) {
        return turn <= blockedThroughTurn;
    }
}
