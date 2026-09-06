package server.session;

import java.time.Duration;
import java.util.Objects;

public record ReconnectionPolicy(Duration turnGracePeriod) {
    public ReconnectionPolicy {
        Objects.requireNonNull(turnGracePeriod, "turnGracePeriod");
        if (turnGracePeriod.isNegative() || turnGracePeriod.isZero()) {
            throw new IllegalArgumentException("turnGracePeriod must be positive");
        }
    }

    public static ReconnectionPolicy defaults() {
        return new ReconnectionPolicy(Duration.ofSeconds(90));
    }
}
