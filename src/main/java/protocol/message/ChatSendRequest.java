package protocol.message;

public record ChatSendRequest(String text) implements ProtocolMessage {
    private static final int MAXIMUM_LENGTH = 500;

    public ChatSendRequest {
        text = MessageFields.requireText(text, "text");
        if (text.length() > MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("text cannot exceed " + MAXIMUM_LENGTH + " characters");
        }
    }
}
