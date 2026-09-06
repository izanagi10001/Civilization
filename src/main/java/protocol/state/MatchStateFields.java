package protocol.state;

public final class MatchStateFields {
    public static final String MATCH_ID = "match.id";
    public static final String MATCH_CREATED_AT = "match.createdAt";
    public static final String LOBBY_ID = "lobby.id";
    public static final String MAP_ID = "map.id";
    public static final String MAP_WIDTH = "map.width";
    public static final String MAP_HEIGHT = "map.height";
    public static final String ROUND = "turn.round";
    public static final String ACTIVE_PLAYER_ID = "turn.activePlayerId";
    public static final String LOCAL_PLAYER_ID = "local.playerId";
    public static final String LOCAL_TURN = "local.activeTurn";
    public static final String PLAYER_COUNT = "players.count";
    public static final String HEX_COUNT = "hexes.count";
    public static final String UNIT_COUNT = "units.count";
    public static final String BUILDING_COUNT = "buildings.count";
    public static final String ALLIANCE_REQUEST_COUNT = "diplomacy.allianceRequests.count";
    public static final String TRADE_OFFER_COUNT = "trade.offers.count";

    private MatchStateFields() {
    }

    public static String player(int index, String property) {
        return indexed("players", index, property);
    }

    public static String hex(int index, String property) {
        return indexed("hexes", index, property);
    }

    public static String unit(int index, String property) {
        return indexed("units", index, property);
    }

    public static String building(int index, String property) {
        return indexed("buildings", index, property);
    }

    public static String allianceRequest(int index, String property) {
        return indexed("diplomacy.allianceRequests", index, property);
    }

    public static String tradeOffer(int index, String property) {
        return indexed("trade.offers", index, property);
    }

    public static String resource(String resourceType) {
        return "local.resources." + resourceType;
    }

    public static String reservedResource(String resourceType) {
        return "local.reservedResources." + resourceType;
    }

    private static String indexed(String group, int index, String property) {
        if (index < 0) throw new IllegalArgumentException("index cannot be negative");
        if (property == null || property.isBlank()) throw new IllegalArgumentException("property cannot be blank");
        return group + '.' + index + '.' + property;
    }
}
