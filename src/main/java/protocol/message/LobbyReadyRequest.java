package protocol.message;

public record LobbyReadyRequest(String lobbyId, boolean ready) implements LobbyMessage {
    public LobbyReadyRequest {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
    }
}
