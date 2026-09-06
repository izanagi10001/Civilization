package server.session;

import model.entity.OwnerId;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class PlayerSessionRegistry {
    private final Clock clock;
    private final Supplier<String> tokens;
    private final ConcurrentHashMap<OwnerId, SessionCredential> credentials = new ConcurrentHashMap<>();

    public PlayerSessionRegistry() {
        this(Clock.systemUTC(), PlayerSessionRegistry::secureToken);
    }

    public PlayerSessionRegistry(Clock clock, Supplier<String> tokens) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tokens = Objects.requireNonNull(tokens, "tokens");
    }

    public SessionCredential issue(OwnerId playerId) {
        return credentials.computeIfAbsent(Objects.requireNonNull(playerId, "playerId"), id ->
                new SessionCredential(id, nextToken(), clock.instant()));
    }

    public Optional<SessionCredential> authenticate(OwnerId playerId, String token) {
        SessionCredential credential = credentials.get(Objects.requireNonNull(playerId, "playerId"));
        if (credential == null || token == null) return Optional.empty();
        byte[] expected = credential.token().getBytes(StandardCharsets.UTF_8);
        byte[] supplied = token.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, supplied) ? Optional.of(credential) : Optional.empty();
    }

    public void revoke(OwnerId playerId) {
        credentials.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    private String nextToken() {
        String token = Objects.requireNonNull(tokens.get(), "generated session token").trim();
        if (token.length() < 32) throw new IllegalStateException("generated session token is too short");
        return token;
    }

    private static String secureToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
