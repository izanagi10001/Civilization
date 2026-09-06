package protocol.message;

import java.util.Objects;

public enum MessageType {
    ACTION_REQUEST(MessageKind.REQUEST, ActionRequest.class),
    ACTION_RESPONSE(MessageKind.RESPONSE, ActionResponse.class),
    ERROR_RESPONSE(MessageKind.ERROR, ErrorResponse.class),
    STATE_UPDATE_BROADCAST(MessageKind.BROADCAST, StateUpdateBroadcast.class),
    LOBBY_CREATE_REQUEST(MessageKind.REQUEST, LobbyCreateRequest.class),
    LOBBY_JOIN_REQUEST(MessageKind.REQUEST, LobbyJoinRequest.class),
    LOBBY_LEAVE_REQUEST(MessageKind.REQUEST, LobbyLeaveRequest.class),
    LOBBY_READY_REQUEST(MessageKind.REQUEST, LobbyReadyRequest.class),
    LOBBY_MAP_SELECTION_REQUEST(MessageKind.REQUEST, LobbyMapSelectionRequest.class),
    LOBBY_START_REQUEST(MessageKind.REQUEST, LobbyStartRequest.class),
    LOBBY_COMMAND_RESPONSE(MessageKind.RESPONSE, LobbyCommandResponse.class),
    LOBBY_STATE_BROADCAST(MessageKind.BROADCAST, LobbyStateBroadcast.class),
    SESSION_RESUME_REQUEST(MessageKind.REQUEST, SessionResumeRequest.class),
    SESSION_RESUME_RESPONSE(MessageKind.RESPONSE, SessionResumeResponse.class),
    CHAT_SEND_REQUEST(MessageKind.REQUEST, ChatSendRequest.class),
    CHAT_SEND_RESPONSE(MessageKind.RESPONSE, ChatSendResponse.class),
    CHAT_MESSAGE_BROADCAST(MessageKind.BROADCAST, ChatMessageBroadcast.class),
    BATTLE_REPORT_BROADCAST(MessageKind.BROADCAST, BattleReportBroadcast.class),
    PING_REQUEST(MessageKind.REQUEST, PingRequest.class),
    PONG_RESPONSE(MessageKind.RESPONSE, PongResponse.class),
    HEARTBEAT_SIGNAL(MessageKind.REQUEST, HeartbeatSignal.class),
    HEARTBEAT_ACKNOWLEDGEMENT(MessageKind.RESPONSE, HeartbeatAcknowledgement.class),
    CURSOR_UPDATE_SIGNAL(MessageKind.REQUEST, CursorUpdateSignal.class),
    CURSOR_POSITION_BROADCAST(MessageKind.BROADCAST, CursorPositionBroadcast.class);

    private final MessageKind kind;
    private final Class<? extends ProtocolMessage> payloadType;

    MessageType(MessageKind kind, Class<? extends ProtocolMessage> payloadType) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.payloadType = Objects.requireNonNull(payloadType, "payloadType");
    }

    public MessageKind kind() {
        return kind;
    }

    public Class<? extends ProtocolMessage> payloadType() {
        return payloadType;
    }
}
