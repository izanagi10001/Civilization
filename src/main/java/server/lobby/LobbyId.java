package server.lobby;

import java.util.Objects;
import java.util.UUID;

public record LobbyId(UUID value) {
    public LobbyId {
        Objects.requireNonNull(value, "value");
    }

    public static LobbyId create() {
        return new LobbyId(UUID.randomUUID());
    }

    public static LobbyId parse(String value) {
        return new LobbyId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
