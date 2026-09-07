package protocol.message;

public record LobbyStartRequest(String lobbyId) implements LobbyMessage {
    public LobbyStartRequest {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
    }
}
