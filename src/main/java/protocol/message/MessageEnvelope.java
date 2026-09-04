package protocol.message;

import protocol.ProtocolVersion;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record MessageEnvelope<T extends ProtocolMessage>(
        int protocolVersion,
        MessageId messageId,
        MessageId correlationId,
        Instant createdAt,
        MessageKind kind,
        MessageType type,
    T payload
) {
    public MessageEnvelope {
        if (!ProtocolVersion.supports(protocolVersion)) {
            throw new IllegalArgumentException("unsupported protocolVersion: " + protocolVersion);
        }
        Objects.requireNonNull(messageId, "messageId");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(payload, "payload");
        if (type.kind() != kind) {
            throw new IllegalArgumentException("message kind does not match message type");
        }
        if (!type.payloadType().isInstance(payload)) {
            throw new IllegalArgumentException("payload does not match message type");
        }
        if (kind == MessageKind.REQUEST && correlationId != null) {
            throw new IllegalArgumentException("requests cannot have a correlationId");
        }
        if ((kind == MessageKind.RESPONSE || kind == MessageKind.ERROR) && correlationId == null) {
            throw new IllegalArgumentException("responses and errors require a correlationId");
        }
    }

    public Optional<MessageId> correlation() {
        return Optional.ofNullable(correlationId);
    }
}
