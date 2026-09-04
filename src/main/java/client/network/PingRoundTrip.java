package client.network;

import java.time.Duration;
import java.util.Objects;

public record PingRoundTrip(long sequence, Duration latency) {
    public PingRoundTrip {
        if (sequence < 0) throw new IllegalArgumentException("sequence cannot be negative");
        Objects.requireNonNull(latency, "latency");
        if (latency.isNegative()) throw new IllegalArgumentException("latency cannot be negative");
    }
}
