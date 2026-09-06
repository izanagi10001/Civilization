package client.match;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record MatchViewState(
        long revision,
        String reason,
        String matchId,
        Instant createdAt,
        String mapId,
        int mapWidth,
        int mapHeight,
        int round,
        String activePlayerId,
        String localPlayerId,
        boolean localTurn,
        boolean starving,
        int townHallHp,
        int townHallMaxHp,
        Map<String, Integer> resources,
        List<RemotePlayerState> players,
        List<RemoteAllianceRequest> allianceRequests,
        List<RemoteHexState> hexes,
        List<RemoteUnitState> units,
        List<RemoteBuildingState> buildings
) {
    public MatchViewState {
        resources = Map.copyOf(resources);
        players = List.copyOf(players);
        allianceRequests = List.copyOf(allianceRequests);
        hexes = List.copyOf(hexes);
        units = List.copyOf(units);
        buildings = List.copyOf(buildings);
    }

    public String activeUsername() {
        return players.stream().filter(player -> player.id().equals(activePlayerId))
                .map(RemotePlayerState::username).findFirst().orElse("Unknown player");
    }
}
