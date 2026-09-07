package server.session;

import model.entity.OwnerId;

import java.time.Instant;
import java.util.Objects;

public record SessionCredential(OwnerId playerId, String token, Instant issuedAt) {
    public SessionCredential {
        Objects.requireNonNull(playerId, "playerId");
        token = Objects.requireNonNull(token, "token");
        if (token.isBlank()) throw new IllegalArgumentException("token cannot be blank");
        Objects.requireNonNull(issuedAt, "issuedAt");
    }
}
