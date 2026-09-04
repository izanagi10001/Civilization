package protocol.message;

import java.util.Objects;
import java.util.UUID;

public record MessageId(UUID value) {
    public MessageId {
        Objects.requireNonNull(value, "value");
    }

    public static MessageId create() {
        return new MessageId(UUID.randomUUID());
    }

    public static MessageId parse(String value) {
        return new MessageId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
