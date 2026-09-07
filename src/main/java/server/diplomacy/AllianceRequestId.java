package server.diplomacy;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record AllianceRequestId(UUID value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public AllianceRequestId {
        Objects.requireNonNull(value, "value");
    }

    public static AllianceRequestId create() {
        return new AllianceRequestId(UUID.randomUUID());
    }

    public static AllianceRequestId parse(String value) {
        return new AllianceRequestId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
