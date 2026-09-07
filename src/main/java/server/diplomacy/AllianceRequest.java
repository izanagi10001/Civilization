package server.diplomacy;

import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

public record AllianceRequest(
        AllianceRequestId id,
        Instant createdAt,
        OwnerId requesterId,
        OwnerId recipientId
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public AllianceRequest {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(recipientId, "recipientId");
        if (requesterId.equals(recipientId)) {
            throw new IllegalArgumentException("an alliance request requires two distinct players");
        }
    }

    public boolean involves(OwnerId playerId) {
        return requesterId.equals(playerId) || recipientId.equals(playerId);
    }

    public boolean isBetween(OwnerId first, OwnerId second) {
        return new PlayerRelationKey(requesterId, recipientId)
                .equals(new PlayerRelationKey(first, second));
    }
}
