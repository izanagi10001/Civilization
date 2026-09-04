package server.network;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Objects;

public record UdpServerConfiguration(
        InetSocketAddress bindAddress,
        int maximumPayloadBytes,
        int receivePollMillis,
        Duration peerTimeout,
        Duration shutdownTimeout
) {
    public static final int DEFAULT_MAXIMUM_PAYLOAD_BYTES = 1_200;

    public UdpServerConfiguration {
        Objects.requireNonNull(bindAddress, "bindAddress");
        Objects.requireNonNull(peerTimeout, "peerTimeout");
        Objects.requireNonNull(shutdownTimeout, "shutdownTimeout");
        if (maximumPayloadBytes < 256 || maximumPayloadBytes > 65_507) {
            throw new IllegalArgumentException("maximumPayloadBytes must be between 256 and 65507");
        }
        if (receivePollMillis < 1) throw new IllegalArgumentException("receivePollMillis must be positive");
        if (peerTimeout.isNegative() || peerTimeout.isZero()) {
            throw new IllegalArgumentException("peerTimeout must be positive");
        }
        if (shutdownTimeout.isNegative() || shutdownTimeout.isZero()) {
            throw new IllegalArgumentException("shutdownTimeout must be positive");
        }
    }

    public static UdpServerConfiguration defaults(int port) {
        if (port < 0 || port > 65_535) throw new IllegalArgumentException("port is out of range");
        return new UdpServerConfiguration(new InetSocketAddress(port), DEFAULT_MAXIMUM_PAYLOAD_BYTES,
                250, Duration.ofSeconds(10), Duration.ofSeconds(2));
    }
}
