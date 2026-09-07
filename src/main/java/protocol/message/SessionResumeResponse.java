package protocol.message;

public record SessionResumeResponse(
        String playerId,
        String matchId,
        long revision,
        String resultCode
) implements ProtocolMessage {
    public SessionResumeResponse {
        playerId = MessageFields.requireText(playerId, "playerId");
        matchId = MessageFields.requireText(matchId, "matchId");
        if (revision < 1) throw new IllegalArgumentException("revision must be positive");
        resultCode = MessageFields.requireToken(resultCode, "resultCode");
    }
}
