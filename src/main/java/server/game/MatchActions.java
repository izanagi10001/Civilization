package server.game;

public final class MatchActions {
    public static final String END_TURN = "END_TURN";
    public static final String MOVE_UNIT = "MOVE_UNIT";
    public static final String DECLARE_WAR = "DECLARE_WAR";
    public static final String REQUEST_ALLIANCE = "REQUEST_ALLIANCE";
    public static final String ACCEPT_ALLIANCE = "ACCEPT_ALLIANCE";
    public static final String REJECT_ALLIANCE = "REJECT_ALLIANCE";
    public static final String BREAK_ALLIANCE = "BREAK_ALLIANCE";
    public static final String CREATE_TRADE_OFFER = "CREATE_TRADE_OFFER";
    public static final String ACCEPT_TRADE_OFFER = "ACCEPT_TRADE_OFFER";
    public static final String REJECT_TRADE_OFFER = "REJECT_TRADE_OFFER";
    public static final String CANCEL_TRADE_OFFER = "CANCEL_TRADE_OFFER";
    public static final String ATTACK_HEX = "ATTACK_HEX";
    public static final String REQUEST_STATE = "REQUEST_STATE";
    public static final String BUILD_APOTHECARY = "BUILD_APOTHECARY";
    public static final String QUEUE_ITEM = "QUEUE_ITEM";
    public static final String USE_ITEM = "USE_ITEM";
    public static final String BUILD_BUILDING = "BUILD_BUILDING";
    public static final String QUEUE_UNIT = "QUEUE_UNIT";
    public static final String QUEUE_TECHNOLOGY = "QUEUE_TECHNOLOGY";
    public static final String QUEUE_TOWN_HALL_UPGRADE = "QUEUE_TOWN_HALL_UPGRADE";
    public static final String STATION_WORKER = "STATION_WORKER";
    public static final String CHEAT_COMMAND = "CHEAT_COMMAND";

    private MatchActions() {
    }
}
