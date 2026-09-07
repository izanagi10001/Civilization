package protocol.message;

public record LobbyCreateRequest(String username) implements LobbyMessage {
    public LobbyCreateRequest {
        username = LobbyFields.requireUsername(username);
    }
}
