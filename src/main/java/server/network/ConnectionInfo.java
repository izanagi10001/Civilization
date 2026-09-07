package server.network;

import java.time.Instant;
import java.util.Objects;

public record ConnectionInfo(ConnectionId id, Instant createdAt, String remoteAddress) {
    public ConnectionInfo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        remoteAddress = Objects.requireNonNull(remoteAddress, "remoteAddress").trim();
        if (remoteAddress.isEmpty()) throw new IllegalArgumentException("remoteAddress cannot be blank");
    }
}
