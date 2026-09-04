package server.network;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record UdpPeerInfo(
        String id,
        InetSocketAddress remoteAddress,
        Instant createdAt,
        Instant lastSeenAt
) {
    public UdpPeerInfo {
        id = UUID.fromString(Objects.requireNonNull(id, "id")).toString();
        Objects.requireNonNull(remoteAddress, "remoteAddress");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");
        if (lastSeenAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("lastSeenAt cannot precede createdAt");
        }
    }

    UdpPeerInfo seenAt(Instant time) {
        return new UdpPeerInfo(id, remoteAddress, createdAt, Objects.requireNonNull(time, "time"));
    }
}
