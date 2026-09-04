package server.lobby;

import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyJoinRequest;
import protocol.message.LobbyLeaveRequest;
import protocol.message.LobbyMapSelectionRequest;
import protocol.message.LobbyMessage;
import protocol.message.LobbyReadyRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.MessageEnvelope;
import protocol.message.MessageKind;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;
import server.network.ClientConnection;
import server.network.ServerMessageHandler;

import java.util.Objects;
import java.util.Set;

public final class LobbyServerMessageHandler implements ServerMessageHandler {
    private static final Set<MessageType> HANDLED_TYPES = Set.of(
            MessageType.LOBBY_CREATE_REQUEST,
            MessageType.LOBBY_JOIN_REQUEST,
            MessageType.LOBBY_LEAVE_REQUEST,
            MessageType.LOBBY_READY_REQUEST,
            MessageType.LOBBY_MAP_SELECTION_REQUEST,
            MessageType.LOBBY_START_REQUEST
    );
    private final LobbyService lobbies;

    public LobbyServerMessageHandler(LobbyService lobbies) {
        this.lobbies = Objects.requireNonNull(lobbies, "lobbies");
    }

    public Set<MessageType> handledTypes() {
        return HANDLED_TYPES;
    }

    @Override
    public void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message) {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(message, "message");
        if (message.kind() != MessageKind.REQUEST || !HANDLED_TYPES.contains(message.type())
                || !(message.payload() instanceof LobbyMessage)) {
            throw new IllegalArgumentException("Lobby endpoint accepts only lobby requests");
        }
        if (message.payload() instanceof LobbyCreateRequest request) {
            lobbies.create(connection.info().id(), cast(message, request));
        } else if (message.payload() instanceof LobbyJoinRequest request) {
            lobbies.join(connection.info().id(), cast(message, request));
        } else if (message.payload() instanceof LobbyLeaveRequest request) {
            lobbies.leave(connection.info().id(), cast(message, request));
        } else if (message.payload() instanceof LobbyReadyRequest request) {
            lobbies.setReady(connection.info().id(), cast(message, request));
        } else if (message.payload() instanceof LobbyMapSelectionRequest request) {
            lobbies.selectMap(connection.info().id(), cast(message, request));
        } else if (message.payload() instanceof LobbyStartRequest request) {
            lobbies.start(connection.info().id(), cast(message, request));
        } else {
            throw new IllegalArgumentException("Unsupported lobby request");
        }
    }

    private static <T extends LobbyMessage> MessageEnvelope<T> cast(
            MessageEnvelope<? extends ProtocolMessage> message,
            T payload
    ) {
        return new MessageEnvelope<>(message.protocolVersion(), message.messageId(), message.correlationId(),
                message.createdAt(), message.kind(), message.type(), payload);
    }
}
