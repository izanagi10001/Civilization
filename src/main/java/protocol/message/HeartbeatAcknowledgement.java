package protocol.message;

public record HeartbeatAcknowledgement(
        long sequence,
        String peerId,
        long serverReceivedAtEpochMilli
) implements RealtimeMessage {
    public HeartbeatAcknowledgement {
        sequence = RealtimeFields.requireSequence(sequence);
        peerId = RealtimeFields.requirePeerId(peerId);
        if (serverReceivedAtEpochMilli < 0) {
            throw new IllegalArgumentException("serverReceivedAtEpochMilli cannot be negative");
        }
    }
}
