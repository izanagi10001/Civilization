package protocol.message;

import protocol.ProtocolVersion;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public final class MessageFactory {
    private final Clock clock;
    private final Supplier<UUID> identifiers;

    public MessageFactory() {
        this(Clock.systemUTC(), UUID::randomUUID);
    }

    public MessageFactory(Clock clock, Supplier<UUID> identifiers) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public MessageEnvelope<ActionRequest> actionRequest(ActionRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.ACTION_REQUEST, null, payload);
    }

    public MessageEnvelope<ActionResponse> actionResponse(
            MessageEnvelope<? extends ProtocolMessage> request,
            ActionResponse payload
    ) {
        return envelope(MessageKind.RESPONSE, MessageType.ACTION_RESPONSE, requestId(request), payload);
    }

    public MessageEnvelope<ErrorResponse> error(
            MessageEnvelope<? extends ProtocolMessage> request,
            ErrorResponse payload
    ) {
        return envelope(MessageKind.ERROR, MessageType.ERROR_RESPONSE, requestId(request), payload);
    }

    public MessageEnvelope<StateUpdateBroadcast> stateUpdate(StateUpdateBroadcast payload) {
        return envelope(MessageKind.BROADCAST, MessageType.STATE_UPDATE_BROADCAST, null, payload);
    }

    public MessageEnvelope<StateUpdateBroadcast> stateUpdate(
            MessageEnvelope<? extends ProtocolMessage> cause,
            StateUpdateBroadcast payload
    ) {
        Objects.requireNonNull(cause, "cause");
        return envelope(MessageKind.BROADCAST, MessageType.STATE_UPDATE_BROADCAST, cause.messageId(), payload);
    }

    public MessageEnvelope<LobbyCreateRequest> lobbyCreateRequest(LobbyCreateRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.LOBBY_CREATE_REQUEST, null, payload);
    }

    public MessageEnvelope<LobbyJoinRequest> lobbyJoinRequest(LobbyJoinRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.LOBBY_JOIN_REQUEST, null, payload);
    }

    public MessageEnvelope<LobbyLeaveRequest> lobbyLeaveRequest(LobbyLeaveRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.LOBBY_LEAVE_REQUEST, null, payload);
    }

    public MessageEnvelope<LobbyReadyRequest> lobbyReadyRequest(LobbyReadyRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.LOBBY_READY_REQUEST, null, payload);
    }

    public MessageEnvelope<LobbyMapSelectionRequest> lobbyMapSelectionRequest(LobbyMapSelectionRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.LOBBY_MAP_SELECTION_REQUEST, null, payload);
    }

    public MessageEnvelope<LobbyStartRequest> lobbyStartRequest(LobbyStartRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.LOBBY_START_REQUEST, null, payload);
    }

    public MessageEnvelope<LobbyCommandResponse> lobbyCommandResponse(
            MessageEnvelope<? extends LobbyMessage> request,
            LobbyCommandResponse payload
    ) {
        return envelope(MessageKind.RESPONSE, MessageType.LOBBY_COMMAND_RESPONSE,
                requestId(request), payload);
    }

    public MessageEnvelope<LobbyStateBroadcast> lobbyState(LobbyStateBroadcast payload) {
        return envelope(MessageKind.BROADCAST, MessageType.LOBBY_STATE_BROADCAST, null, payload);
    }

    public MessageEnvelope<LobbyStateBroadcast> lobbyState(
            MessageEnvelope<? extends LobbyMessage> cause,
            LobbyStateBroadcast payload
    ) {
        Objects.requireNonNull(cause, "cause");
        return envelope(MessageKind.BROADCAST, MessageType.LOBBY_STATE_BROADCAST,
                cause.messageId(), payload);
    }

    public MessageEnvelope<SessionResumeRequest> sessionResumeRequest(SessionResumeRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.SESSION_RESUME_REQUEST, null, payload);
    }

    public MessageEnvelope<SessionResumeResponse> sessionResumeResponse(
            MessageEnvelope<SessionResumeRequest> request,
            SessionResumeResponse payload
    ) {
        return envelope(MessageKind.RESPONSE, MessageType.SESSION_RESUME_RESPONSE,
                requestId(request), payload);
    }

    public MessageEnvelope<ChatSendRequest> chatSendRequest(ChatSendRequest payload) {
        return envelope(MessageKind.REQUEST, MessageType.CHAT_SEND_REQUEST, null, payload);
    }

    public MessageEnvelope<ChatSendResponse> chatSendResponse(
            MessageEnvelope<ChatSendRequest> request,
            ChatSendResponse payload
    ) {
        return envelope(MessageKind.RESPONSE, MessageType.CHAT_SEND_RESPONSE,
                requestId(request), payload);
    }

    public MessageEnvelope<ChatMessageBroadcast> chatMessage(ChatMessageBroadcast payload) {
        return envelope(MessageKind.BROADCAST, MessageType.CHAT_MESSAGE_BROADCAST, null, payload);
    }

    public MessageEnvelope<BattleReportBroadcast> battleReport(BattleReportBroadcast payload) {
        return envelope(MessageKind.BROADCAST, MessageType.BATTLE_REPORT_BROADCAST, null, payload);
    }

    private MessageId requestId(MessageEnvelope<? extends ProtocolMessage> request) {
        Objects.requireNonNull(request, "request");
        if (request.kind() != MessageKind.REQUEST) {
            throw new IllegalArgumentException("correlated response requires a request envelope");
        }
        return request.messageId();
    }

    private <T extends ProtocolMessage> MessageEnvelope<T> envelope(
            MessageKind kind,
            MessageType type,
            MessageId correlationId,
            T payload
    ) {
        UUID identifier = Objects.requireNonNull(identifiers.get(), "generated message identifier");
        return new MessageEnvelope<>(ProtocolVersion.CURRENT, new MessageId(identifier), correlationId,
                clock.instant(), kind, type, payload);
    }
}
