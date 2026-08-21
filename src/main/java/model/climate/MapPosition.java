package model.climate;

import java.io.Serial;
import java.io.Serializable;

public record MapPosition(int row, int column) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public MapPosition {
        if (row < 0 || column < 0) throw new IllegalArgumentException("position");
    }
}
