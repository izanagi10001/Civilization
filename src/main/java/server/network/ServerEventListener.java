package server.network;

import java.net.InetSocketAddress;

public interface ServerEventListener {
    default void onServerStarted(InetSocketAddress address) {
    }

    default void onServerStopped() {
    }

    default void onClientConnected(ConnectionInfo connection) {
    }

    default void onClientDisconnected(ConnectionInfo connection, ConnectionTermination termination) {
    }

    default void onServerFailure(String operation, Throwable failure) {
    }

    static ServerEventListener noop() {
        return new ServerEventListener() {
        };
    }
}
