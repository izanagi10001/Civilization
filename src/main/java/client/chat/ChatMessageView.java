package client.chat;

import protocol.message.ChatMessageBroadcast;

import java.time.Instant;
import java.util.Objects;

public record ChatMessageView(
        String id,
        Instant createdAt,
        String channelId,
        String senderPlayerId,
        String senderUsername,
        String text
) {
    public ChatMessageView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(channelId, "channelId");
        Objects.requireNonNull(senderPlayerId, "senderPlayerId");
        Objects.requireNonNull(senderUsername, "senderUsername");
        Objects.requireNonNull(text, "text");
    }

    public static ChatMessageView from(ChatMessageBroadcast message) {
        ChatMessageBroadcast value = Objects.requireNonNull(message, "message");
        return new ChatMessageView(value.id(), value.createdAt(), value.channelId(),
                value.senderPlayerId(), value.senderUsername(), value.text());
    }
}
