package protocol.message;

import java.util.Objects;
import java.util.UUID;

final class RealtimeFields {
    private RealtimeFields() {
    }

    static long requireSequence(long sequence) {
        if (sequence < 0) throw new IllegalArgumentException("sequence cannot be negative");
        return sequence;
    }

    static double requireNormalizedCoordinate(double coordinate, String name) {
        if (!Double.isFinite(coordinate) || coordinate < 0.0 || coordinate > 1.0) {
            throw new IllegalArgumentException(name + " must be between 0 and 1");
        }
        return coordinate;
    }

    static String requirePeerId(String peerId) {
        String value = Objects.requireNonNull(peerId, "peerId").trim();
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("peerId must be a UUID", exception);
        }
    }
}
