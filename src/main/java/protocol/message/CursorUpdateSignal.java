package protocol.message;

public record CursorUpdateSignal(long sequence, double normalizedX, double normalizedY)
        implements RealtimeMessage {
    public CursorUpdateSignal {
        sequence = RealtimeFields.requireSequence(sequence);
        normalizedX = RealtimeFields.requireNormalizedCoordinate(normalizedX, "normalizedX");
        normalizedY = RealtimeFields.requireNormalizedCoordinate(normalizedY, "normalizedY");
    }
}
