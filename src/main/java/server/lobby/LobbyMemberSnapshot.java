package server.lobby;

import model.entity.OwnerId;

import java.time.Instant;
import java.util.Objects;

public record LobbyMemberSnapshot(
        OwnerId playerId,
        String username,
        Instant joinedAt,
        boolean ready,
        boolean host
) {
    public LobbyMemberSnapshot {
        Objects.requireNonNull(playerId, "playerId");
        username = Objects.requireNonNull(username, "username");
        Objects.requireNonNull(joinedAt, "joinedAt");
    }
}
