package client.session;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record ResumeCredentials(String playerId, String token) {
    public ResumeCredentials {
        playerId = requireText(playerId, "playerId");
        token = requireText(token, "token");
    }

    public static Optional<ResumeCredentials> from(Map<String, String> result) {
        Objects.requireNonNull(result, "result");
        String playerId = result.get("playerId");
        String token = result.get("resumeToken");
        if (playerId == null || playerId.isBlank() || token == null || token.isBlank()) return Optional.empty();
        return Optional.of(new ResumeCredentials(playerId, token));
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
