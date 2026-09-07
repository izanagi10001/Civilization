package protocol.message;

public record LobbyLeaveRequest(String lobbyId) implements LobbyMessage {
    public LobbyLeaveRequest {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
    }
}
