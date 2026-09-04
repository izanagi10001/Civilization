package client.lobby;

public enum LobbyViewStatus {
    WAITING,
    STARTED;

    public static LobbyViewStatus fromProtocol(String value) {
        try {
            return valueOf(value);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new IllegalArgumentException("Unsupported lobby status: " + value, exception);
        }
    }
}
