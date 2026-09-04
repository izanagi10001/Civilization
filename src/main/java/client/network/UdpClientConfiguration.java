package client.network;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Objects;

public record UdpClientConfiguration(
        InetSocketAddress serverAddress,
        int maximumPayloadBytes,
        int outboundQueueCapacity,
        int receivePollMillis,
        Duration heartbeatInterval
) {
    public UdpClientConfiguration {
        Objects.requireNonNull(serverAddress, "serverAddress");
        Objects.requireNonNull(heartbeatInterval, "heartbeatInterval");
        if (maximumPayloadBytes < 256 || maximumPayloadBytes > 65_507) {
            throw new IllegalArgumentException("maximumPayloadBytes must be between 256 and 65507");
        }
        if (outboundQueueCapacity < 1) {
            throw new IllegalArgumentException("outboundQueueCapacity must be positive");
        }
        if (receivePollMillis < 1) throw new IllegalArgumentException("receivePollMillis must be positive");
        if (heartbeatInterval.isNegative() || heartbeatInterval.isZero()) {
            throw new IllegalArgumentException("heartbeatInterval must be positive");
        }
    }

    public static UdpClientConfiguration defaults(String host, int port) {
        Objects.requireNonNull(host, "host");
        if (host.isBlank()) throw new IllegalArgumentException("host cannot be blank");
        if (port < 1 || port > 65_535) throw new IllegalArgumentException("port is out of range");
        return new UdpClientConfiguration(new InetSocketAddress(host, port),
                1_200, 64, 250, Duration.ofSeconds(2));
    }
}
