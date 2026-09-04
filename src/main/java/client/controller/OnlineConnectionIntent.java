package client.controller;

import java.util.Objects;

public record OnlineConnectionIntent(
        String host,
        int port,
        String username,
        LobbyEntryMode mode,
        String lobbyId
) {
    public OnlineConnectionIntent {
        host = requireText(host, "host", 255);
        if (port < 1 || port > 65_535) throw new IllegalArgumentException("port is out of range");
        username = requireText(username, "username", 32);
        Objects.requireNonNull(mode, "mode");
        lobbyId = Objects.requireNonNullElse(lobbyId, "").trim();
        if (mode == LobbyEntryMode.JOIN && (lobbyId.isEmpty() || lobbyId.length() > 64
                || lobbyId.chars().anyMatch(Character::isISOControl))) {
            throw new IllegalArgumentException("lobbyId is invalid");
        }
    }

    public static OnlineConnectionIntent create(String host, int port, String username) {
        return new OnlineConnectionIntent(host, port, username, LobbyEntryMode.CREATE, "");
    }

    public static OnlineConnectionIntent join(String host, int port, String username, String lobbyId) {
        return new OnlineConnectionIntent(host, port, username, LobbyEntryMode.JOIN, lobbyId);
    }

    private static String requireText(String value, String field, int maximumLength) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty() || text.length() > maximumLength
                || text.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(field + " is invalid");
        }
        return text;
    }
}
