package protocol.message;

import java.util.Map;

public record LobbyCommandResponse(
        String lobbyId,
        String command,
        String resultCode,
        long revision,
        Map<String, String> result
) implements LobbyMessage {
    public LobbyCommandResponse {
        lobbyId = LobbyFields.requireIdentifier(lobbyId, "lobbyId");
        command = MessageFields.requireToken(command, "command");
        resultCode = MessageFields.requireToken(resultCode, "resultCode");
        revision = LobbyFields.requireRevision(revision);
        result = MessageFields.immutableMap(result, "result");
    }
}
