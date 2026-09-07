package client.match;

import java.time.Instant;
import java.util.Objects;

public record RemoteAllianceRequest(
        String id,
        Instant createdAt,
        String requesterId,
        String requesterUsername,
        String recipientId,
        String recipientUsername
) {
    public RemoteAllianceRequest {
        id = requireText(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        requesterId = requireText(requesterId, "requesterId");
        requesterUsername = requireText(requesterUsername, "requesterUsername");
        recipientId = requireText(recipientId, "recipientId");
        recipientUsername = requireText(recipientUsername, "recipientUsername");
        if (requesterId.equals(recipientId)) {
            throw new IllegalArgumentException("an alliance request requires distinct players");
        }
    }

    public boolean incomingFor(String playerId) {
        return recipientId.equals(playerId);
    }

    public boolean between(String firstPlayerId, String secondPlayerId) {
        return requesterId.equals(firstPlayerId) && recipientId.equals(secondPlayerId)
                || requesterId.equals(secondPlayerId) && recipientId.equals(firstPlayerId);
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
