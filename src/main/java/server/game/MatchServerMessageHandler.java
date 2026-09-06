package server.game;

import protocol.message.ActionRequest;
import protocol.message.MessageEnvelope;
import protocol.message.MessageKind;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;
import server.network.ClientConnection;
import server.network.ServerMessageHandler;

import java.util.Objects;

public final class MatchServerMessageHandler implements ServerMessageHandler {
    private final MatchDirectory matches;

    public MatchServerMessageHandler(MatchDirectory matches) {
        this.matches = Objects.requireNonNull(matches, "matches");
    }

    @Override
    public void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message) {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(message, "message");
        if (message.kind() != MessageKind.REQUEST
                || message.type() != MessageType.ACTION_REQUEST
                || !(message.payload() instanceof ActionRequest request)) {
            throw new IllegalArgumentException("Match endpoint accepts only action requests");
        }
        matches.handle(connection.info().id(), cast(message, request));
    }

    private static MessageEnvelope<ActionRequest> cast(
            MessageEnvelope<? extends ProtocolMessage> message,
            ActionRequest payload
    ) {
        return new MessageEnvelope<>(message.protocolVersion(), message.messageId(), message.correlationId(),
                message.createdAt(), message.kind(), message.type(), payload);
    }
}
