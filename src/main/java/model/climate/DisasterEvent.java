package model.climate;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

public final class DisasterEvent implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final int turn;
    private final DisasterType type;
    private final MapPosition center;
    private final List<MapPosition> affectedPositions;
    private final List<MapPosition> pathPositions;
    private final boolean visibleToPlayer;

    public DisasterEvent(int turn, DisasterType type, MapPosition center,
                         List<MapPosition> affectedPositions, boolean visibleToPlayer) {
        this(turn, type, center, affectedPositions, List.of(), visibleToPlayer);
    }

    public DisasterEvent(int turn, DisasterType type, MapPosition center,
                         List<MapPosition> affectedPositions, List<MapPosition> pathPositions,
                         boolean visibleToPlayer) {
        if (turn <= 0) throw new IllegalArgumentException("turn");
        this.turn = turn;
        this.type = Objects.requireNonNull(type, "type");
        this.center = Objects.requireNonNull(center, "center");
        this.affectedPositions = List.copyOf(Objects.requireNonNull(affectedPositions, "affectedPositions"));
        this.pathPositions = List.copyOf(Objects.requireNonNull(pathPositions, "pathPositions"));
        this.visibleToPlayer = visibleToPlayer;
    }

    public int turn() { return turn; }
    public DisasterType type() { return type; }
    public MapPosition center() { return center; }
    public List<MapPosition> affectedPositions() { return affectedPositions; }
    public List<MapPosition> pathPositions() { return pathPositions == null ? List.of() : pathPositions; }
    public boolean visibleToPlayer() { return visibleToPlayer; }

    @Override
    public boolean equals(Object candidate) {
        if (this == candidate) return true;
        if (!(candidate instanceof DisasterEvent other)) return false;
        return turn == other.turn && visibleToPlayer == other.visibleToPlayer
                && type == other.type && center.equals(other.center)
                && affectedPositions.equals(other.affectedPositions)
                && pathPositions().equals(other.pathPositions());
    }

    @Override
    public int hashCode() {
        return Objects.hash(turn, type, center, affectedPositions, pathPositions(), visibleToPlayer);
    }

    @Override
    public String toString() {
        return "DisasterEvent[turn=" + turn + ", type=" + type + ", center=" + center
                + ", affectedPositions=" + affectedPositions + ", pathPositions=" + pathPositions()
                + ", visibleToPlayer=" + visibleToPlayer + ']';
    }
}
