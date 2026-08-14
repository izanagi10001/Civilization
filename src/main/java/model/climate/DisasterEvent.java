package model.climate;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

public record DisasterEvent(int turn, DisasterType type, MapPosition center,
                            List<MapPosition> affectedPositions, boolean visibleToPlayer) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public DisasterEvent {
        if (turn <= 0) throw new IllegalArgumentException("turn");
        if (type == null || center == null) throw new IllegalArgumentException("disaster");
        affectedPositions = List.copyOf(affectedPositions);
    }
}
