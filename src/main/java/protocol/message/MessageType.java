package protocol.message;

import java.util.Objects;

public enum MessageType {
    ACTION_REQUEST(MessageKind.REQUEST, ActionRequest.class),
    ACTION_RESPONSE(MessageKind.RESPONSE, ActionResponse.class),
    ERROR_RESPONSE(MessageKind.ERROR, ErrorResponse.class),
    STATE_UPDATE_BROADCAST(MessageKind.BROADCAST, StateUpdateBroadcast.class),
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
