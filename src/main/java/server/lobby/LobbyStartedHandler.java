package server.lobby;

@FunctionalInterface
public interface LobbyStartedHandler {
    void onLobbyStarted(LobbySnapshot snapshot);

    static LobbyStartedHandler noop() {
        return snapshot -> {
        };
    }
}
