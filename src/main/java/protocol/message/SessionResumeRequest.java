package protocol.message;

public record SessionResumeRequest(String playerId, String resumeToken) implements ProtocolMessage {
    public SessionResumeRequest {
        playerId = MessageFields.requireText(playerId, "playerId");
        resumeToken = MessageFields.requireText(resumeToken, "resumeToken");
    }
}
