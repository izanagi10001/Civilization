package model.entity;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record OwnerId(UUID value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public OwnerId {
        Objects.requireNonNull(value, "value");
    }

    public static OwnerId create() {
        return new OwnerId(UUID.randomUUID());
    }

    public static OwnerId parse(String value) {
        return new OwnerId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
