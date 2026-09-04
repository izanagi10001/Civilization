package client.lobby;

import protocol.message.LobbyStateBroadcast;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LobbyViewState(
        String lobbyId,
        long revision,
        LobbyViewStatus status,
        Instant createdAt,
        String localPlayerId,
        String hostPlayerId,
        Optional<String> selectedMapId,
        List<String> availableMapIds,
        int minimumPlayers,
        int maximumPlayers,
        List<LobbyPlayerState> players
) {
    public LobbyViewState {
        lobbyId = requireText(lobbyId, "lobbyId");
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        localPlayerId = Objects.requireNonNullElse(localPlayerId, "").trim();
        hostPlayerId = requireText(hostPlayerId, "hostPlayerId");
        selectedMapId = Objects.requireNonNull(selectedMapId, "selectedMapId")
                .map(String::trim).filter(value -> !value.isEmpty());
        availableMapIds = List.copyOf(Objects.requireNonNull(availableMapIds, "availableMapIds"));
        if (minimumPlayers < 1) throw new IllegalArgumentException("minimumPlayers must be positive");
        if (maximumPlayers < minimumPlayers) {
            throw new IllegalArgumentException("maximumPlayers cannot be below minimumPlayers");
        }
        players = List.copyOf(Objects.requireNonNull(players, "players"));
        if (players.isEmpty() || players.size() > maximumPlayers) {
            throw new IllegalArgumentException("player count is outside the lobby capacity");
        }
    }

    public static LobbyViewState from(
            LobbyStateBroadcast source,
            String localPlayerId,
            List<String> availableMapIds,
            int minimumPlayers,
            int maximumPlayers
    ) {
        LobbyStateBroadcast state = Objects.requireNonNull(source, "source");
        return new LobbyViewState(state.lobbyId(), state.revision(),
                LobbyViewStatus.fromProtocol(state.status()), state.createdAt(), localPlayerId,
                state.hostPlayerId(), Optional.ofNullable(state.selectedMapId()), availableMapIds,
                minimumPlayers, maximumPlayers,
                state.players().stream().map(LobbyPlayerState::from).toList());
    }

    public Optional<LobbyPlayerState> localPlayer() {
        return players.stream().filter(player -> player.playerId().equals(localPlayerId)).findFirst();
    }

    public boolean isLocalHost() {
        return !localPlayerId.isEmpty() && hostPlayerId.equals(localPlayerId);
    }

    public boolean isLocalReady() {
        return localPlayer().map(LobbyPlayerState::ready).orElse(false);
    }

    public boolean allPlayersReady() {
        return players.stream().allMatch(LobbyPlayerState::ready);
    }

    public boolean canStart() {
        return status == LobbyViewStatus.WAITING && isLocalHost() && selectedMapId.isPresent()
                && players.size() >= minimumPlayers && allPlayersReady();
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
