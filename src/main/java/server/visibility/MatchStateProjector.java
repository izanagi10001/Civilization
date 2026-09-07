package server.visibility;

import model.buildings.Building;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Unit;
import protocol.message.StateUpdateBroadcast;
import protocol.state.MatchStateFields;
import server.game.AuthoritativeMatchState;
import server.game.MatchPlayer;
import server.diplomacy.AllianceRequest;
import server.trade.PlayerTradeOffer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class MatchStateProjector {
    public StateUpdateBroadcast project(
            AuthoritativeMatchState match,
            OwnerId viewerId,
            long revision,
            String reason
    ) {
        Objects.requireNonNull(match, "match");
        MatchPlayer viewer = match.requirePlayer(viewerId);
        if (revision != match.revision()) throw new IllegalArgumentException("projection revision is inconsistent");
        Set<MapPosition> currentlyVisible = match.visibleHexes(viewerId);
        LinkedHashMap<String, String> state = new LinkedHashMap<>();
        putMetadata(state, match, viewer);
        putPlayers(state, match, viewer.playerId());
        putAllianceRequests(state, match, viewer.playerId());
        putTradeOffers(state, match, viewer.playerId());
        putResources(state, viewer);
        new ApothecaryStateProjector().project(state, match, viewer);
        new server.economy.EconomyStateProjector().project(state, match, viewer);
        putHexes(state, match, viewer, currentlyVisible);
        putUnits(state, match, viewerId, currentlyVisible);
        putBuildings(state, match, viewerId, currentlyVisible);
        return new StateUpdateBroadcast(revision, reason, state);
    }

    private static void putMetadata(
            Map<String, String> state,
            AuthoritativeMatchState match,
            MatchPlayer viewer
    ) {
        state.put(MatchStateFields.MATCH_ID, match.id().toString());
        state.put(MatchStateFields.MATCH_STATUS, match.status().name());
        state.put(MatchStateFields.WINNER_ID, match.winnerId().map(OwnerId::toString).orElse(""));
        state.put(MatchStateFields.LOCAL_ELIMINATED,
                String.valueOf(match.isEliminated(viewer.playerId())));
        state.put(MatchStateFields.MATCH_CREATED_AT, match.createdAt().toString());
        state.put(MatchStateFields.LOBBY_ID, match.lobbyId());
        state.put(MatchStateFields.MAP_ID, match.mapId());
        state.put(MatchStateFields.MAP_WIDTH, String.valueOf(match.gameMap().getWidth()));
        state.put(MatchStateFields.MAP_HEIGHT, String.valueOf(match.gameMap().getHeight()));
        state.put(MatchStateFields.ROUND, String.valueOf(match.round()));
        state.put(MatchStateFields.ACTIVE_PLAYER_ID, match.activePlayerId().toString());
        state.put(MatchStateFields.LOCAL_PLAYER_ID, viewer.playerId().toString());
        state.put(MatchStateFields.LOCAL_TURN,
                String.valueOf(!match.finished() && match.activePlayerId().equals(viewer.playerId())));
        state.put("local.starving",
                String.valueOf(viewer.gameState().getFoodSecurityState().isStarving()));
        state.put("local.townHallHp",
                String.valueOf(viewer.gameState().getPlayerTownHall().getHitPoints()));
        state.put("local.townHallMaxHp",
                String.valueOf(viewer.gameState().getPlayerTownHall().getMaxHitPoints()));
    }

    private static void putPlayers(
            Map<String, String> state,
            AuthoritativeMatchState match,
            OwnerId viewerId
    ) {
        List<MatchPlayer> players = match.players();
        state.put(MatchStateFields.PLAYER_COUNT, String.valueOf(players.size()));
        for (int index = 0; index < players.size(); index++) {
            int fieldIndex = index;
            MatchPlayer player = players.get(index);
            state.put(MatchStateFields.player(index, "id"), player.playerId().toString());
            state.put(MatchStateFields.player(index, "username"), player.username());
            state.put(MatchStateFields.player(index, "createdAt"), player.createdAt().toString());
            state.put(MatchStateFields.player(index, "connected"), String.valueOf(player.connected()));
            state.put(MatchStateFields.player(index, "relation"),
                    match.relation(viewerId, player.playerId()).name());
            player.reconnectDeadline().ifPresent(deadline -> state.put(
                    MatchStateFields.player(fieldIndex, "reconnectDeadline"), deadline.toString()));
        }
    }

    private static void putResources(Map<String, String> state, MatchPlayer viewer) {
        for (ResourceType resource : List.of(
                ResourceType.FOOD,
                ResourceType.WOOD,
                ResourceType.STONE,
                ResourceType.IRON
        )) {
            state.put(MatchStateFields.resource(resource.name()), String.valueOf(
                    viewer.gameState().getPlayerTownHall().getTreasury().getAmount(resource)));
            state.put(MatchStateFields.reservedResource(resource.name()), String.valueOf(
                    viewer.gameState().getPlayerTownHall().getTreasury().getReservedAmount(resource)));
        }
    }

    private static void putTradeOffers(
            Map<String, String> state,
            AuthoritativeMatchState match,
            OwnerId viewerId
    ) {
        List<PlayerTradeOffer> offers = match.tradeOffersFor(viewerId);
        state.put(MatchStateFields.TRADE_OFFER_COUNT, String.valueOf(offers.size()));
        for (int index = 0; index < offers.size(); index++) {
            PlayerTradeOffer offer = offers.get(index);
            state.put(MatchStateFields.tradeOffer(index, "id"), offer.id().toString());
            state.put(MatchStateFields.tradeOffer(index, "createdAt"), offer.createdAt().toString());
            state.put(MatchStateFields.tradeOffer(index, "requesterId"), offer.requesterId().toString());
            state.put(MatchStateFields.tradeOffer(index, "requesterUsername"),
                    match.requirePlayer(offer.requesterId()).username());
            state.put(MatchStateFields.tradeOffer(index, "recipientId"), offer.recipientId().toString());
            state.put(MatchStateFields.tradeOffer(index, "recipientUsername"),
                    match.requirePlayer(offer.recipientId()).username());
            for (ResourceType resource : List.of(
                    ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON)) {
                state.put(MatchStateFields.tradeOffer(index, "offered." + resource.name()),
                        String.valueOf(offer.offeredResources().getOrDefault(resource, 0)));
                state.put(MatchStateFields.tradeOffer(index, "requested." + resource.name()),
                        String.valueOf(offer.requestedResources().getOrDefault(resource, 0)));
            }
        }
    }

    private static void putAllianceRequests(
            Map<String, String> state,
            AuthoritativeMatchState match,
            OwnerId viewerId
    ) {
        List<AllianceRequest> requests = match.allianceRequestsFor(viewerId);
        state.put(MatchStateFields.ALLIANCE_REQUEST_COUNT, String.valueOf(requests.size()));
        for (int index = 0; index < requests.size(); index++) {
            AllianceRequest request = requests.get(index);
            state.put(MatchStateFields.allianceRequest(index, "id"), request.id().toString());
            state.put(MatchStateFields.allianceRequest(index, "createdAt"), request.createdAt().toString());
            state.put(MatchStateFields.allianceRequest(index, "requesterId"),
                    request.requesterId().toString());
            state.put(MatchStateFields.allianceRequest(index, "requesterUsername"),
                    match.requirePlayer(request.requesterId()).username());
            state.put(MatchStateFields.allianceRequest(index, "recipientId"),
                    request.recipientId().toString());
            state.put(MatchStateFields.allianceRequest(index, "recipientUsername"),
                    match.requirePlayer(request.recipientId()).username());
        }
    }

    private static void putHexes(
            Map<String, String> state,
            AuthoritativeMatchState match,
            MatchPlayer viewer,
            Set<MapPosition> currentlyVisible
    ) {
        List<MapPosition> explored = viewer.exploredHexes().stream()
                .sorted(Comparator.comparingInt(MapPosition::row).thenComparingInt(MapPosition::column))
                .toList();
        state.put(MatchStateFields.HEX_COUNT, String.valueOf(explored.size()));
        for (int index = 0; index < explored.size(); index++) {
            int fieldIndex = index;
            MapPosition position = explored.get(index);
            Hex hex = match.gameMap().getHex(position.row(), position.column());
            boolean visible = currentlyVisible.contains(position);
            state.put(MatchStateFields.hex(index, "row"), String.valueOf(position.row()));
            state.put(MatchStateFields.hex(index, "column"), String.valueOf(position.column()));
            state.put(MatchStateFields.hex(index, "terrain"), hex.getTerrainType().name());
            state.put(MatchStateFields.hex(index, "visibility"), visible ? "CURRENT" : "EXPLORED");
            if (hex.getResourceType() != null && hex.getResourceType() != ResourceType.NONE) {
                state.put(MatchStateFields.hex(index, "resource"), hex.getResourceType().name());
                if (visible) {
                    state.put(MatchStateFields.hex(index, "resourceCapacity"),
                            String.valueOf(hex.getResourceCapacity()));
                }
            }
            match.territoryOwner(position)
                    .filter(owner -> owner.equals(viewer.playerId()) || visible)
                    .ifPresent(owner -> state.put(
                            MatchStateFields.hex(fieldIndex, "territoryOwnerId"), owner.toString()));
            if (visible) putRiverCount(state, match, hex, index);
        }
    }

    private static void putRiverCount(
            Map<String, String> state,
            AuthoritativeMatchState match,
            Hex hex,
            int index
    ) {
        long riverEdges = match.gameMap().getEdges().stream()
                .filter(edge -> edge.hasRiver() && edge.contains(hex))
                .count();
        if (riverEdges > 0) {
            state.put(MatchStateFields.hex(index, "riverEdges"), String.valueOf(riverEdges));
        }
    }

    private static void putUnits(
            Map<String, String> state,
            AuthoritativeMatchState match,
            OwnerId viewerId,
            Set<MapPosition> currentlyVisible
    ) {
        List<Unit> visibleUnits = new ArrayList<>();
        for (Hex hex : match.gameMap().getAllHexes()) {
            for (Unit unit : hex.getUnits()) {
                MapPosition position = new MapPosition(hex.getRow(), hex.getCol());
                if (unit.isOwnedBy(viewerId) || currentlyVisible.contains(position)) visibleUnits.add(unit);
            }
        }
        visibleUnits.sort(Comparator.comparing(unit -> unit.getId().toString()));
        state.put(MatchStateFields.UNIT_COUNT, String.valueOf(visibleUnits.size()));
        for (int index = 0; index < visibleUnits.size(); index++) {
            Unit unit = visibleUnits.get(index);
            state.put(MatchStateFields.unit(index, "id"), unit.getId().toString());
            state.put(MatchStateFields.unit(index, "ownerId"), unit.getOwnerId().toString());
            state.put(MatchStateFields.unit(index, "type"), unit.getClass().getSimpleName());
            state.put(MatchStateFields.unit(index, "row"), String.valueOf(unit.getCurrentHex().getRow()));
            state.put(MatchStateFields.unit(index, "column"), String.valueOf(unit.getCurrentHex().getCol()));
            state.put(MatchStateFields.unit(index, "hitPoints"), String.valueOf(unit.getHitPoints()));
            state.put(MatchStateFields.unit(index, "maxHitPoints"), String.valueOf(unit.getMaxHitPoints()));
            if (unit.isOwnedBy(viewerId)) {
                state.put(MatchStateFields.unit(index, "actionPoints"), String.valueOf(unit.getActionPoints()));
                state.put(MatchStateFields.unit(index, "maxActionPoints"),
                        String.valueOf(unit.getMaxActionPoints()));
                if (unit.getActiveItemEffect() != null) {
                    state.put(MatchStateFields.unit(index, "itemEffect"), unit.getActiveItemEffect().name());
                    state.put(MatchStateFields.unit(index, "itemEffectTurn"),
                            String.valueOf(unit.getItemEffectTurn()));
                }
            }
        }
    }

    private static void putBuildings(
            Map<String, String> state,
            AuthoritativeMatchState match,
            OwnerId viewerId,
            Set<MapPosition> currentlyVisible
    ) {
        List<Building> visibleBuildings = match.gameMap().getAllHexes().stream()
                .map(Hex::getBuilding)
                .filter(Objects::nonNull)
                .filter(Building::isActive)
                .filter(building -> building.isOwnedBy(viewerId)
                        || currentlyVisible.contains(new MapPosition(
                        building.getCurrentHex().getRow(), building.getCurrentHex().getCol())))
                .sorted(Comparator.comparing(building -> building.getId().toString()))
                .toList();
        state.put(MatchStateFields.BUILDING_COUNT, String.valueOf(visibleBuildings.size()));
        for (int index = 0; index < visibleBuildings.size(); index++) {
            Building building = visibleBuildings.get(index);
            state.put(MatchStateFields.building(index, "id"), building.getId().toString());
            state.put(MatchStateFields.building(index, "ownerId"), building.getOwnerId().toString());
            state.put(MatchStateFields.building(index, "type"), building.getClass().getSimpleName());
            state.put(MatchStateFields.building(index, "row"),
                    String.valueOf(building.getCurrentHex().getRow()));
            state.put(MatchStateFields.building(index, "column"),
                    String.valueOf(building.getCurrentHex().getCol()));
            state.put(MatchStateFields.building(index, "hitPoints"),
                    String.valueOf(building.getHitPoints()));
            state.put(MatchStateFields.building(index, "maxHitPoints"),
                    String.valueOf(building.getMaxHitPoints()));
        }
    }
}
