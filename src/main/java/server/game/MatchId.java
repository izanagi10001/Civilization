package server.game;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record MatchId(UUID value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public MatchId {
        Objects.requireNonNull(value, "value");
    }

    public static MatchId create() {
        return new MatchId(UUID.randomUUID());
    }

    public static MatchId parse(String value) {
        return new MatchId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
