package protocol.message;

public record PingRequest(long sequence) implements RealtimeMessage {
    public PingRequest {
        sequence = RealtimeFields.requireSequence(sequence);
    }
}
