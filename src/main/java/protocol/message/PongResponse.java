package protocol.message;

public record PongResponse(long sequence, long serverReceivedAtEpochMilli) implements RealtimeMessage {
    public PongResponse {
        sequence = RealtimeFields.requireSequence(sequence);
        if (serverReceivedAtEpochMilli < 0) {
            throw new IllegalArgumentException("serverReceivedAtEpochMilli cannot be negative");
        }
    }
}
