package protocol.message;

public record LobbyJoinRequest(String lobbyId, String username) implements LobbyMessage {
    public LobbyJoinRequest {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
        username = LobbyFields.requireUsername(username);
    }
}
