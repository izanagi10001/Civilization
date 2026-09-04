package server.lobby;

import model.entity.OwnerId;

import java.time.Instant;
import java.util.Objects;

final class LobbyMember {
    private final OwnerId playerId;
    private final String username;
    private final Instant joinedAt;
    private boolean ready;

    LobbyMember(OwnerId playerId, String username, Instant joinedAt) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.username = requireUsername(username);
        this.joinedAt = Objects.requireNonNull(joinedAt, "joinedAt");
    }

    OwnerId playerId() {
        return playerId;
    }

    String username() {
        return username;
    }

    boolean ready() {
        return ready;
    }

    boolean setReady(boolean value) {
        if (ready == value) return false;
        ready = value;
        return true;
    }

    LobbyMemberSnapshot snapshot(boolean host) {
        return new LobbyMemberSnapshot(playerId, username, joinedAt, ready, host);
    }

    private static String requireUsername(String username) {
        String value = Objects.requireNonNull(username, "username").trim();
        if (value.isEmpty() || value.length() > 32 || value.chars().anyMatch(Character::isISOControl)) {
            throw new LobbyException(LobbyErrorCode.INVALID_USERNAME,
                    "Username must contain 1 to 32 visible characters.");
        }
        return value;
    }
}
