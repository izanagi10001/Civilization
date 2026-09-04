package client.network;

import protocol.message.MessageId;

import java.util.Objects;

public record SendReceipt(MessageId messageId, SendStatus status, int queuedMessages, String detail) {
    public SendReceipt {
        Objects.requireNonNull(messageId, "messageId");
        Objects.requireNonNull(status, "status");
        if (queuedMessages < 0) throw new IllegalArgumentException("queuedMessages cannot be negative");
        detail = Objects.requireNonNullElse(detail, "");
    }

    public boolean accepted() {
        return status == SendStatus.QUEUED;
    }
}
