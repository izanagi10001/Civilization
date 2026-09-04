package protocol.message;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

final class LobbyFields {
    private static final int MAX_IDENTIFIER_LENGTH = 64;
    private static final int MAX_USERNAME_LENGTH = 32;
    private static final int MAX_PLAYERS = 64;

    private LobbyFields() {
    }

    static String requireIdentifier(String value, String fieldName) {
        return requireVisibleText(value, fieldName, MAX_IDENTIFIER_LENGTH, false);
    }

    static String requireOptionalIdentifier(String value, String fieldName) {
        return requireVisibleText(value, fieldName, MAX_IDENTIFIER_LENGTH, true);
    }

    static String requireUsername(String value) {
        return requireVisibleText(value, "username", MAX_USERNAME_LENGTH, false);
    }

    static long requireRevision(long revision) {
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        return revision;
    }

    static List<LobbyPlayerView> immutablePlayers(List<LobbyPlayerView> players) {
        List<LobbyPlayerView> copy = List.copyOf(Objects.requireNonNull(players, "players"));
        if (copy.isEmpty() || copy.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException("players must contain 1 to " + MAX_PLAYERS + " entries");
        }
        Set<String> identifiers = new HashSet<>();
        Set<String> usernames = new HashSet<>();
        for (LobbyPlayerView player : copy) {
            if (!identifiers.add(player.playerId())) {
                throw new IllegalArgumentException("players contain a duplicate playerId");
            }
            if (!usernames.add(player.username().toLowerCase(java.util.Locale.ROOT))) {
                throw new IllegalArgumentException("players contain a duplicate username");
            }
        }
        return copy;
    }

    private static String requireVisibleText(
            String value,
            String fieldName,
            int maximumLength,
            boolean allowEmpty
    ) {
        String text = Objects.requireNonNull(value, fieldName).trim();
        if ((!allowEmpty && text.isEmpty()) || text.length() > maximumLength
                || text.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(fieldName + " is invalid");
        }
        return text;
    }
}
