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
