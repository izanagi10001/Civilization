package server.chat;

import model.entity.OwnerId;

import java.util.List;
import java.util.Objects;

public record ChatAudience(String channelId, String senderUsername, List<OwnerId> recipients) {
    public ChatAudience {
        channelId = requireText(channelId, "channelId");
        senderUsername = requireText(senderUsername, "senderUsername");
        recipients = List.copyOf(Objects.requireNonNull(recipients, "recipients"));
        if (recipients.isEmpty()) throw new IllegalArgumentException("recipients cannot be empty");
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
