package server.network;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Objects;

public record TcpServerConfiguration(
        InetSocketAddress bindAddress,
        int backlog,
        int maximumFrameBytes,
        int readTimeoutMillis,
        Duration shutdownTimeout
) {
    public static final int DEFAULT_MAXIMUM_FRAME_BYTES = 1_048_576;

    public TcpServerConfiguration {
        Objects.requireNonNull(bindAddress, "bindAddress");
        Objects.requireNonNull(shutdownTimeout, "shutdownTimeout");
        if (backlog < 1) throw new IllegalArgumentException("backlog must be positive");
        if (maximumFrameBytes < 1) throw new IllegalArgumentException("maximumFrameBytes must be positive");
        if (readTimeoutMillis < 0) throw new IllegalArgumentException("readTimeoutMillis cannot be negative");
        if (shutdownTimeout.isNegative() || shutdownTimeout.isZero()) {
            throw new IllegalArgumentException("shutdownTimeout must be positive");
        }
    }

    public static TcpServerConfiguration defaults(int port) {
        if (port < 0 || port > 65_535) throw new IllegalArgumentException("port is out of range");
        return new TcpServerConfiguration(new InetSocketAddress(port), 64,
                DEFAULT_MAXIMUM_FRAME_BYTES, 0, Duration.ofSeconds(5));
    }
}
