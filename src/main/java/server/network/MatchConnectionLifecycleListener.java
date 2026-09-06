package server.network;

import server.game.MatchDirectory;

import java.net.InetSocketAddress;
import java.util.Objects;

public final class MatchConnectionLifecycleListener implements ServerEventListener {
    private final MatchDirectory matches;
    private final ServerEventListener delegate;

    public MatchConnectionLifecycleListener(MatchDirectory matches, ServerEventListener delegate) {
        this.matches = Objects.requireNonNull(matches, "matches");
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
            matches.disconnect(connection.id());
        } finally {
            delegate.onClientDisconnected(connection, termination);
        }
    }

    @Override
    public void onServerFailure(String operation, Throwable failure) {
        delegate.onServerFailure(operation, failure);
    }
}
