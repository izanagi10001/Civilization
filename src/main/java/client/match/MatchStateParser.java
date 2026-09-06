package client.match;

import client.state.ClientState;
import protocol.state.MatchStateFields;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MatchStateParser {
    public MatchViewState parse(ClientState source) {
        ClientState state = Objects.requireNonNull(source, "source");
        Map<String, String> values = state.visibleState();
        return new MatchViewState(
                state.revision(), state.reason(), required(values, MatchStateFields.MATCH_ID),
                instant(values, MatchStateFields.MATCH_CREATED_AT),
                required(values, MatchStateFields.MAP_ID),
                integer(values, MatchStateFields.MAP_WIDTH, -1),
                integer(values, MatchStateFields.MAP_HEIGHT, -1),
                integer(values, MatchStateFields.ROUND, -1),
                required(values, MatchStateFields.ACTIVE_PLAYER_ID),
                required(values, MatchStateFields.LOCAL_PLAYER_ID),
                bool(values, MatchStateFields.LOCAL_TURN),
                bool(values, "local.starving"),
                integer(values, "local.townHallHp", 0),
                integer(values, "local.townHallMaxHp", 0),
                resources(values), reservedResources(values), players(values),
                allianceRequests(values), tradeOffers(values), hexes(values),
                units(values), buildings(values)
        );
    }

    private static Map<String, Integer> resources(Map<String, String> values) {
        LinkedHashMap<String, Integer> result = new LinkedHashMap<>();
        for (String type : List.of("FOOD", "WOOD", "STONE", "IRON")) {
            result.put(type, integer(values, MatchStateFields.resource(type), 0));
        }
        return result;
    }

    private static Map<String, Integer> reservedResources(Map<String, String> values) {
        LinkedHashMap<String, Integer> result = new LinkedHashMap<>();
        for (String type : List.of("FOOD", "WOOD", "STONE", "IRON")) {
            result.put(type, integer(values, MatchStateFields.reservedResource(type), 0));
        }
        return result;
    }

    private static List<RemotePlayerState> players(Map<String, String> values) {
        List<RemotePlayerState> result = new ArrayList<>();
        for (int index = 0; index < integer(values, MatchStateFields.PLAYER_COUNT, 0); index++) {
            result.add(new RemotePlayerState(
                    required(values, MatchStateFields.player(index, "id")),
                    required(values, MatchStateFields.player(index, "username")),
                    instant(values, MatchStateFields.player(index, "createdAt")),
                    bool(values, MatchStateFields.player(index, "connected")),
                    optionalInstant(values, MatchStateFields.player(index, "reconnectDeadline")),
                    values.getOrDefault(MatchStateFields.player(index, "relation"), "NEUTRAL")
            ));
        }
        return result;
    }

    private static List<RemoteHexState> hexes(Map<String, String> values) {
        List<RemoteHexState> result = new ArrayList<>();
        for (int index = 0; index < integer(values, MatchStateFields.HEX_COUNT, 0); index++) {
            result.add(new RemoteHexState(
                    integer(values, MatchStateFields.hex(index, "row"), -1),
                    integer(values, MatchStateFields.hex(index, "column"), -1),
                    required(values, MatchStateFields.hex(index, "terrain")),
                    "CURRENT".equals(required(values, MatchStateFields.hex(index, "visibility"))),
                    values.getOrDefault(MatchStateFields.hex(index, "resource"), ""),
                    values.getOrDefault(MatchStateFields.hex(index, "territoryOwnerId"), ""),
                    integer(values, MatchStateFields.hex(index, "riverEdges"), 0)
            ));
        }
        return result;
    }

    private static List<RemoteTradeOffer> tradeOffers(Map<String, String> values) {
        List<RemoteTradeOffer> result = new ArrayList<>();
        for (int index = 0; index < integer(values, MatchStateFields.TRADE_OFFER_COUNT, 0); index++) {
            LinkedHashMap<String, Integer> offered = new LinkedHashMap<>();
            LinkedHashMap<String, Integer> requested = new LinkedHashMap<>();
            for (String resource : List.of("FOOD", "WOOD", "STONE", "IRON")) {
                int offeredAmount = integer(values,
                        MatchStateFields.tradeOffer(index, "offered." + resource), 0);
                int requestedAmount = integer(values,
                        MatchStateFields.tradeOffer(index, "requested." + resource), 0);
                if (offeredAmount > 0) offered.put(resource, offeredAmount);
                if (requestedAmount > 0) requested.put(resource, requestedAmount);
            }
            result.add(new RemoteTradeOffer(
                    required(values, MatchStateFields.tradeOffer(index, "id")),
                    instant(values, MatchStateFields.tradeOffer(index, "createdAt")),
                    required(values, MatchStateFields.tradeOffer(index, "requesterId")),
                    required(values, MatchStateFields.tradeOffer(index, "requesterUsername")),
                    required(values, MatchStateFields.tradeOffer(index, "recipientId")),
                    required(values, MatchStateFields.tradeOffer(index, "recipientUsername")),
                    offered, requested
            ));
        }
        return result;
    }

    private static List<RemoteAllianceRequest> allianceRequests(Map<String, String> values) {
        List<RemoteAllianceRequest> result = new ArrayList<>();
        for (int index = 0; index < integer(values, MatchStateFields.ALLIANCE_REQUEST_COUNT, 0); index++) {
            result.add(new RemoteAllianceRequest(
                    required(values, MatchStateFields.allianceRequest(index, "id")),
                    instant(values, MatchStateFields.allianceRequest(index, "createdAt")),
                    required(values, MatchStateFields.allianceRequest(index, "requesterId")),
                    required(values, MatchStateFields.allianceRequest(index, "requesterUsername")),
                    required(values, MatchStateFields.allianceRequest(index, "recipientId")),
                    required(values, MatchStateFields.allianceRequest(index, "recipientUsername"))
            ));
        }
        return result;
    }

    private static List<RemoteUnitState> units(Map<String, String> values) {
        List<RemoteUnitState> result = new ArrayList<>();
        for (int index = 0; index < integer(values, MatchStateFields.UNIT_COUNT, 0); index++) {
            result.add(new RemoteUnitState(
                    required(values, MatchStateFields.unit(index, "id")),
                    required(values, MatchStateFields.unit(index, "ownerId")),
                    required(values, MatchStateFields.unit(index, "type")),
                    integer(values, MatchStateFields.unit(index, "row"), -1),
                    integer(values, MatchStateFields.unit(index, "column"), -1),
                    integer(values, MatchStateFields.unit(index, "hitPoints"), 0),
                    integer(values, MatchStateFields.unit(index, "maxHitPoints"), 0),
                    integer(values, MatchStateFields.unit(index, "actionPoints"), -1),
                    integer(values, MatchStateFields.unit(index, "maxActionPoints"), -1)
            ));
        }
        return result;
    }

    private static List<RemoteBuildingState> buildings(Map<String, String> values) {
        List<RemoteBuildingState> result = new ArrayList<>();
        for (int index = 0; index < integer(values, MatchStateFields.BUILDING_COUNT, 0); index++) {
            result.add(new RemoteBuildingState(
                    required(values, MatchStateFields.building(index, "id")),
                    required(values, MatchStateFields.building(index, "ownerId")),
                    required(values, MatchStateFields.building(index, "type")),
                    integer(values, MatchStateFields.building(index, "row"), -1),
                    integer(values, MatchStateFields.building(index, "column"), -1),
                    integer(values, MatchStateFields.building(index, "hitPoints"), 0),
                    integer(values, MatchStateFields.building(index, "maxHitPoints"), 0)
            ));
        }
        return result;
    }

    private static boolean bool(Map<String, String> values, String key) {
        String value = required(values, key);
        if (!value.equals("true") && !value.equals("false")) {
            throw new IllegalArgumentException("invalid boolean field: " + key);
        }
        return Boolean.parseBoolean(value);
    }

    private static int integer(Map<String, String> values, String key, int defaultValue) {
        String value = values.get(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("invalid integer field: " + key, exception);
        }
    }

    private static Instant instant(Map<String, String> values, String key) {
        try {
            return Instant.parse(required(values, key));
        } catch (java.time.format.DateTimeParseException exception) {
            throw new IllegalArgumentException("invalid timestamp field: " + key, exception);
        }
    }

    private static java.util.Optional<Instant> optionalInstant(Map<String, String> values, String key) {
        return values.containsKey(key) ? java.util.Optional.of(instant(values, key)) : java.util.Optional.empty();
    }

    private static String required(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("missing state field: " + key);
        return value;
    }
}
