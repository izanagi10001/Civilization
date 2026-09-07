package protocol.message;

public record HeartbeatSignal(long sequence) implements RealtimeMessage {
    public HeartbeatSignal {
        sequence = RealtimeFields.requireSequence(sequence);
    }
}
