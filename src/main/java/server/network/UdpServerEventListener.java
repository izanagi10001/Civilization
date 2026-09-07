package server.network;

import java.net.InetSocketAddress;

public interface UdpServerEventListener {
    default void onServerStarted(InetSocketAddress address) {
    }

    default void onServerStopped() {
    }

    default void onPeerAvailable(UdpPeerInfo peer) {
    }

    default void onPeerExpired(UdpPeerInfo peer) {
    }

    default void onPacketDiscarded(UdpDiscardedPacket packet) {
    }

    default void onServerFailure(String operation, Throwable failure) {
    }

    static UdpServerEventListener noop() {
        return new UdpServerEventListener() {
        };
    }
}
