package client.network;

import java.net.InetSocketAddress;
import java.util.Objects;

public record TcpClientConfiguration(
        InetSocketAddress serverAddress,
        int maximumFrameBytes,
        int outboundQueueCapacity,
        int connectTimeoutMillis
) {
    public TcpClientConfiguration {
        Objects.requireNonNull(serverAddress, "serverAddress");
        if (maximumFrameBytes < 1) throw new IllegalArgumentException("maximumFrameBytes must be positive");
        if (outboundQueueCapacity < 1) {
            throw new IllegalArgumentException("outboundQueueCapacity must be positive");
        }
        if (connectTimeoutMillis < 1) throw new IllegalArgumentException("connectTimeoutMillis must be positive");
    }

    public static TcpClientConfiguration defaults(String host, int port) {
        Objects.requireNonNull(host, "host");
        if (host.isBlank()) throw new IllegalArgumentException("host cannot be blank");
        if (port < 1 || port > 65_535) throw new IllegalArgumentException("port is out of range");
        return new TcpClientConfiguration(new InetSocketAddress(host, port),
                1_048_576, 256, 5_000);
    }
}
