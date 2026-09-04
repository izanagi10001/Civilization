package server.network;

import java.net.InetSocketAddress;
import java.util.Objects;

public record UdpDiscardedPacket(
        InetSocketAddress source,
        UdpPacketDiscardReason reason,
        String detail
) {
    public UdpDiscardedPacket {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(reason, "reason");
        detail = Objects.requireNonNullElse(detail, "").trim();
        if (detail.isEmpty()) throw new IllegalArgumentException("detail cannot be blank");
    }
}
