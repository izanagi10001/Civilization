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
    public static final String ITEM_COUNT = "local.items.count";
    public static final String INVENTORY_ID = "local.items.inventoryId";
    public static final String INVENTORY_CREATED_AT = "local.items.inventoryCreatedAt";
    public static final String APOTHECARY_COUNT = "local.apothecaries.count";
    public static final String TOWN_HALL_LEVEL = "local.townHallLevel";
    public static final String ECONOMY_OPTIONS = "local.economy.options";
    public static final String APOTHECARY_OPTIONS = "local.apothecary.options";
    public static final String ECONOMY_SUMMARY = "local.economy.summary";
    public static final String MATCH_STATUS = "match.status";
    public static final String WINNER_ID = "match.winnerId";
    public static final String LOCAL_ELIMINATED = "local.eliminated";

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

    public static String item(int index, String property) {
        return indexed("local.items", index, property);
    }

    public static String apothecary(int index, String property) {
        return indexed("local.apothecaries", index, property);
    }

    public static String actionOption(String group, int index, String property) {
        return indexed(group, index, property);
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
