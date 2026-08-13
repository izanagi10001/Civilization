package model.entity;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record EntityId(UUID value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public EntityId {
        Objects.requireNonNull(value, "value");
    }

    public static EntityId create() {
        return new EntityId(UUID.randomUUID());
    }

    public static EntityId parse(String value) {
        return new EntityId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
