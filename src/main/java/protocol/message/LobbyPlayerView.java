package protocol.message;

import java.time.Instant;
import java.util.Objects;

public record LobbyPlayerView(
        String playerId,
        String username,
        Instant joinedAt,
        boolean ready,
        boolean host
) {
    public LobbyPlayerView {
        playerId = LobbyFields.requireIdentifier(playerId, "playerId");
        username = LobbyFields.requireUsername(username);
        Objects.requireNonNull(joinedAt, "joinedAt");
    }
}
