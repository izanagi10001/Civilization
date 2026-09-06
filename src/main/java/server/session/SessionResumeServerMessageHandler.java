package server.session;

import protocol.message.MessageEnvelope;
import protocol.message.MessageKind;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;
import protocol.message.SessionResumeRequest;
import server.network.ClientConnection;
import server.network.ServerMessageHandler;

import java.util.Objects;

public final class SessionResumeServerMessageHandler implements ServerMessageHandler {
    private final SessionResumeService sessions;

    public SessionResumeServerMessageHandler(SessionResumeService sessions) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
    }

    @Override
    public void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message) {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(message, "message");
        if (message.kind() != MessageKind.REQUEST
                || message.type() != MessageType.SESSION_RESUME_REQUEST
                || !(message.payload() instanceof SessionResumeRequest request)) {
            throw new IllegalArgumentException("Session endpoint accepts only resume requests");
        }
        sessions.resume(connection.info().id(), cast(message, request));
    }

    private static MessageEnvelope<SessionResumeRequest> cast(
            MessageEnvelope<? extends ProtocolMessage> message,
            SessionResumeRequest payload
    ) {
        return new MessageEnvelope<>(message.protocolVersion(), message.messageId(), message.correlationId(),
                message.createdAt(), message.kind(), message.type(), payload);
    }
}
