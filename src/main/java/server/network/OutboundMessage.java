package server.network;

import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

import java.util.Objects;

public record OutboundMessage(
        ConnectionId recipient,
        MessageEnvelope<? extends ProtocolMessage> message
) {
    public OutboundMessage {
        Objects.requireNonNull(recipient, "recipient");
        Objects.requireNonNull(message, "message");
    }
}
