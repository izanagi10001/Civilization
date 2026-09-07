package server.network;

import server.lobby.LobbyService;

import java.net.InetSocketAddress;
import java.util.Objects;

public final class LobbyConnectionLifecycleListener implements ServerEventListener {
    private final LobbyService lobbies;
    private final ServerEventListener delegate;

    public LobbyConnectionLifecycleListener(LobbyService lobbies) {
        this(lobbies, ServerEventListener.noop());
    }

    public LobbyConnectionLifecycleListener(LobbyService lobbies, ServerEventListener delegate) {
        this.lobbies = Objects.requireNonNull(lobbies, "lobbies");
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void onServerStarted(InetSocketAddress address) {
        delegate.onServerStarted(address);
    }

    @Override
    public void onServerStopped() {
        delegate.onServerStopped();
    }

    @Override
    public void onClientConnected(ConnectionInfo connection) {
        delegate.onClientConnected(connection);
    }

    @Override
    public void onClientDisconnected(ConnectionInfo connection, ConnectionTermination termination) {
        try {
            lobbies.disconnect(connection.id());
        } finally {
            delegate.onClientDisconnected(connection, termination);
        }
    }

    @Override
    public void onServerFailure(String operation, Throwable failure) {
        delegate.onServerFailure(operation, failure);
    }
}
