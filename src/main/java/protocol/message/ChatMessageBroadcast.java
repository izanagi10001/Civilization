package protocol.message;

import java.time.Instant;
import java.util.Objects;

public record ChatMessageBroadcast(
        String id,
        Instant createdAt,
        String channelId,
        String senderPlayerId,
        String senderUsername,
        String text
) implements ProtocolMessage {
    public ChatMessageBroadcast {
        id = MessageFields.requireText(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        channelId = MessageFields.requireText(channelId, "channelId");
        senderPlayerId = MessageFields.requireText(senderPlayerId, "senderPlayerId");
        senderUsername = MessageFields.requireText(senderUsername, "senderUsername");
        text = MessageFields.requireText(text, "text");
        if (text.length() > 500) throw new IllegalArgumentException("text cannot exceed 500 characters");
    }
}
