package server.lobby;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class LobbyException extends RuntimeException {
    private final LobbyErrorCode code;
    private final Map<String, String> details;

    public LobbyException(LobbyErrorCode code, String message) {
        this(code, message, Map.of());
    }

    public LobbyException(LobbyErrorCode code, String message, Map<String, String> details) {
        super(requireMessage(message));
        this.code = Objects.requireNonNull(code, "code");
        this.details = Map.copyOf(new LinkedHashMap<>(Objects.requireNonNull(details, "details")));
    }

    public LobbyErrorCode code() {
        return code;
    }

    public Map<String, String> details() {
        return details;
    }

    private static String requireMessage(String message) {
        String value = Objects.requireNonNull(message, "message").trim();
        if (value.isEmpty()) throw new IllegalArgumentException("message cannot be blank");
        return value;
    }
}
