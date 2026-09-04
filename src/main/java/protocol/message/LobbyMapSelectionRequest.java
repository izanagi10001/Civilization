package protocol.message;

public record LobbyMapSelectionRequest(String lobbyId, String mapId) implements LobbyMessage {
    public LobbyMapSelectionRequest {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
        mapId = LobbyFields.requireIdentifier(mapId, "mapId");
    }
}
