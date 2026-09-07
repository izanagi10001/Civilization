package protocol.message;

public record CursorPositionBroadcast(
        String peerId,
        long sequence,
        double normalizedX,
        double normalizedY
) implements RealtimeMessage {
    public CursorPositionBroadcast {
        peerId = RealtimeFields.requirePeerId(peerId);
        sequence = RealtimeFields.requireSequence(sequence);
        normalizedX = RealtimeFields.requireNormalizedCoordinate(normalizedX, "normalizedX");
        normalizedY = RealtimeFields.requireNormalizedCoordinate(normalizedY, "normalizedY");
    }
}
