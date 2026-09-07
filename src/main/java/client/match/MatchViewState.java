package client.match;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record MatchViewState(
        long revision,
        String reason,
        String matchId,
        String matchStatus,
        String winnerId,
        boolean localEliminated,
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
        Map<String, Integer> reservedResources,
        List<RemotePlayerState> players,
        List<RemoteAllianceRequest> allianceRequests,
        List<RemoteTradeOffer> tradeOffers,
        List<RemoteHexState> hexes,
        List<RemoteUnitState> units,
        List<RemoteBuildingState> buildings,
        RemoteProductionState production
) {
    public MatchViewState {
        resources = Map.copyOf(resources);
        reservedResources = Map.copyOf(reservedResources);
        players = List.copyOf(players);
        allianceRequests = List.copyOf(allianceRequests);
        tradeOffers = List.copyOf(tradeOffers);
        hexes = List.copyOf(hexes);
        units = List.copyOf(units);
        buildings = List.copyOf(buildings);
    }

    public String activeUsername() {
        return players.stream().filter(player -> player.id().equals(activePlayerId))
                .map(RemotePlayerState::username).findFirst().orElse("Unknown player");
    }

    public boolean finished() { return "FINISHED".equals(matchStatus); }
    public boolean localVictory() { return finished() && localPlayerId.equals(winnerId); }
}
