package server.network;

import server.identity.ConnectionIdentityRegistry;

import java.net.InetSocketAddress;
import java.util.Objects;

public final class IdentityLifecycleListener implements ServerEventListener {
    private final ConnectionIdentityRegistry identities;
    private final ServerEventListener delegate;

    public IdentityLifecycleListener(ConnectionIdentityRegistry identities) {
        this(identities, ServerEventListener.noop());
    }

    public IdentityLifecycleListener(
            ConnectionIdentityRegistry identities,
            ServerEventListener delegate
    ) {
        this.identities = Objects.requireNonNull(identities, "identities");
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
            delegate.onClientDisconnected(connection, termination);
        } finally {
            identities.revoke(connection.id());
        }
    }

    @Override
    public void onServerFailure(String operation, Throwable failure) {
        delegate.onServerFailure(operation, failure);
    }
}
