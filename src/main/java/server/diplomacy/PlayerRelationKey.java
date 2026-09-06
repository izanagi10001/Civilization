package server.diplomacy;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

record PlayerRelationKey(OwnerId first, OwnerId second) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    PlayerRelationKey {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        if (first.equals(second)) throw new IllegalArgumentException("a player cannot relate to itself");
        if (first.toString().compareTo(second.toString()) > 0) {
            OwnerId swap = first;
            first = second;
            second = swap;
        }
    }
}
