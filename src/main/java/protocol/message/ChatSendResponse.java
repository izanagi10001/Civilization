package protocol.message;

public record ChatSendResponse(String chatMessageId, String resultCode) implements ProtocolMessage {
    public ChatSendResponse {
        chatMessageId = MessageFields.requireText(chatMessageId, "chatMessageId");
        resultCode = MessageFields.requireToken(resultCode, "resultCode");
    }
}
