package client.match;

import java.time.Instant;
import java.util.Optional;

public record RemoteApothecaryState(
        String id,
        int row,
        int column,
        boolean operational,
        String orderId,
        Optional<Instant> orderCreatedAt,
        String queuedType,
        int turnsRemaining
) {
}
