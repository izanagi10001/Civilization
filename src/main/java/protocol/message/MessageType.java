package protocol.message;

import java.util.Objects;

public enum MessageType {
    ACTION_REQUEST(MessageKind.REQUEST, ActionRequest.class),
    ACTION_RESPONSE(MessageKind.RESPONSE, ActionResponse.class),
    ERROR_RESPONSE(MessageKind.ERROR, ErrorResponse.class),
    STATE_UPDATE_BROADCAST(MessageKind.BROADCAST, StateUpdateBroadcast.class);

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
