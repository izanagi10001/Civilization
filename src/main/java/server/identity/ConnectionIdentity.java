package server.identity;

import model.entity.OwnerId;
import server.network.ConnectionId;

import java.time.Instant;
import java.util.Objects;

public record ConnectionIdentity(
        ConnectionId connectionId,
        OwnerId playerId,
        Instant authenticatedAt
) {
    public ConnectionIdentity {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(authenticatedAt, "authenticatedAt");
    }
}
