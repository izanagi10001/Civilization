package protocol.message;

import protocol.ProtocolVersion;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public final class RealtimeMessageFactory {
    private final Clock clock;
    private final Supplier<UUID> identifiers;

    public RealtimeMessageFactory() {
        this(Clock.systemUTC(), UUID::randomUUID);
    }

    public RealtimeMessageFactory(Clock clock, Supplier<UUID> identifiers) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public MessageEnvelope<PingRequest> ping(long sequence) {
        return request(MessageType.PING_REQUEST, new PingRequest(sequence));
    }

    public MessageEnvelope<PongResponse> pong(MessageEnvelope<PingRequest> request) {
        Objects.requireNonNull(request, "request");
        long receivedAt = clock.millis();
        return response(MessageType.PONG_RESPONSE, request,
                new PongResponse(request.payload().sequence(), receivedAt));
    }

    public MessageEnvelope<HeartbeatSignal> heartbeat(long sequence) {
        return request(MessageType.HEARTBEAT_SIGNAL, new HeartbeatSignal(sequence));
    }

    public MessageEnvelope<HeartbeatAcknowledgement> heartbeatAcknowledgement(
            MessageEnvelope<HeartbeatSignal> request,
            String peerId
    ) {
        Objects.requireNonNull(request, "request");
        return response(MessageType.HEARTBEAT_ACKNOWLEDGEMENT, request,
                new HeartbeatAcknowledgement(request.payload().sequence(), peerId, clock.millis()));
    }

    public MessageEnvelope<CursorUpdateSignal> cursorUpdate(
            long sequence,
            double normalizedX,
            double normalizedY
    ) {
        return request(MessageType.CURSOR_UPDATE_SIGNAL,
                new CursorUpdateSignal(sequence, normalizedX, normalizedY));
    }

    public MessageEnvelope<CursorPositionBroadcast> cursorPosition(
            String peerId,
            CursorUpdateSignal position
    ) {
        Objects.requireNonNull(position, "position");
        return broadcast(MessageType.CURSOR_POSITION_BROADCAST,
                new CursorPositionBroadcast(peerId, position.sequence(),
                        position.normalizedX(), position.normalizedY()));
    }

    private <T extends RealtimeMessage> MessageEnvelope<T> request(MessageType type, T payload) {
        return envelope(MessageKind.REQUEST, type, null, payload);
    }

    private <T extends RealtimeMessage> MessageEnvelope<T> response(
            MessageType type,
            MessageEnvelope<? extends RealtimeMessage> request,
            T payload
    ) {
        if (request.kind() != MessageKind.REQUEST) {
            throw new IllegalArgumentException("realtime response requires a request envelope");
        }
        return envelope(MessageKind.RESPONSE, type, request.messageId(), payload);
    }

    private <T extends RealtimeMessage> MessageEnvelope<T> broadcast(MessageType type, T payload) {
        return envelope(MessageKind.BROADCAST, type, null, payload);
    }

    private <T extends RealtimeMessage> MessageEnvelope<T> envelope(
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
