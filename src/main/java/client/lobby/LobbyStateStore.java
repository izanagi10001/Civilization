package client.lobby;

import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyStateBroadcast;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class LobbyStateStore {
    private static final int DEFAULT_MINIMUM_PLAYERS = 2;
    private static final int DEFAULT_MAXIMUM_PLAYERS = 64;
    private final AtomicReference<SessionMetadata> metadata = new AtomicReference<>(SessionMetadata.empty());
    private final AtomicReference<LobbyViewState> current = new AtomicReference<>();

    public Optional<LobbyViewState> current() {
        return Optional.ofNullable(current.get());
    }

    public void apply(LobbyCommandResponse response) {
        LobbyCommandResponse command = Objects.requireNonNull(response, "response");
        metadata.updateAndGet(existing -> existing.merge(command));
        if ("LOBBY_LEFT".equals(command.resultCode())) current.set(null);
    }

    public boolean apply(LobbyStateBroadcast broadcast) {
        LobbyStateBroadcast source = Objects.requireNonNull(broadcast, "broadcast");
        SessionMetadata session = metadata.get();
        LobbyViewState candidate = LobbyViewState.from(source, session.playerId(), session.availableMapIds(),
                session.minimumPlayers(), session.maximumPlayers());
        while (true) {
            LobbyViewState existing = current.get();
            if (existing != null && existing.lobbyId().equals(candidate.lobbyId())
                    && candidate.revision() <= existing.revision()) return false;
            if (current.compareAndSet(existing, candidate)) return true;
        }
    }

    public void clear() {
        current.set(null);
        metadata.set(SessionMetadata.empty());
    }

    private record SessionMetadata(
            String playerId,
            List<String> availableMapIds,
            int minimumPlayers,
            int maximumPlayers
    ) {
        private static SessionMetadata empty() {
            return new SessionMetadata("", List.of(), DEFAULT_MINIMUM_PLAYERS, DEFAULT_MAXIMUM_PLAYERS);
        }

        private SessionMetadata merge(LobbyCommandResponse response) {
            String nextPlayerId = response.result().getOrDefault("playerId", playerId).trim();
            List<String> nextMaps = parseMaps(response.result().get("availableMapIds"), availableMapIds);
            int nextMinimum = parsePositive(response.result().get("minimumPlayers"), minimumPlayers);
            int nextMaximum = parsePositive(response.result().get("maximumPlayers"), maximumPlayers);
            if (nextMaximum < nextMinimum) return this;
            return new SessionMetadata(nextPlayerId, nextMaps, nextMinimum, nextMaximum);
        }

        private static List<String> parseMaps(String value, List<String> fallback) {
            if (value == null || value.isBlank()) return fallback;
            List<String> parsed = Arrays.stream(value.split(",")).map(String::trim)
                    .filter(entry -> !entry.isEmpty()).distinct().toList();
            return parsed.isEmpty() ? fallback : parsed;
        }

        private static int parsePositive(String value, int fallback) {
            if (value == null) return fallback;
            try {
                int parsed = Integer.parseInt(value);
                return parsed > 0 ? parsed : fallback;
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
    }
}
