package client.match;

import java.time.Instant;
import java.util.Optional;

public record RemotePlayerState(
        String id,
        String username,
        Instant createdAt,
        boolean connected,
        Optional<Instant> reconnectDeadline,
        String relation
) {
    public RemotePlayerState {
        reconnectDeadline = java.util.Objects.requireNonNull(reconnectDeadline, "reconnectDeadline");
        relation = java.util.Objects.requireNonNull(relation, "relation");
    }
}
