package protocol.message;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record LobbyStateBroadcast(
        String lobbyId,
        long revision,
        String status,
        Instant createdAt,
        String hostPlayerId,
        String selectedMapId,
        List<LobbyPlayerView> players
) implements LobbyMessage {
    public LobbyStateBroadcast {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
        revision = LobbyFields.requireRevision(revision);
        status = MessageFields.requireToken(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        hostPlayerId = LobbyFields.requireIdentifier(hostPlayerId, "hostPlayerId");
        selectedMapId = LobbyFields.requireOptionalIdentifier(selectedMapId, "selectedMapId");
        players = LobbyFields.immutablePlayers(players);
        String expectedHostPlayerId = hostPlayerId;
        long hostCount = players.stream().filter(LobbyPlayerView::host).count();
        if (hostCount != 1 || players.stream().noneMatch(player -> player.host()
                && player.playerId().equals(expectedHostPlayerId))) {
            throw new IllegalArgumentException("players must contain exactly the selected host");
        }
    }
}
