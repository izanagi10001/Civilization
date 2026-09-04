package client.lobby;

import protocol.message.LobbyPlayerView;

import java.time.Instant;
import java.util.Objects;

public record LobbyPlayerState(
        String playerId,
        String username,
        Instant joinedAt,
        boolean ready,
        boolean host
) {
    public LobbyPlayerState {
        playerId = requireText(playerId, "playerId");
        username = requireText(username, "username");
        Objects.requireNonNull(joinedAt, "joinedAt");
    }

    public static LobbyPlayerState from(LobbyPlayerView source) {
        LobbyPlayerView player = Objects.requireNonNull(source, "source");
        return new LobbyPlayerState(player.playerId(), player.username(), player.joinedAt(),
                player.ready(), player.host());
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
