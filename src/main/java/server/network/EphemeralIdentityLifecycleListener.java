package server.network;

import model.entity.OwnerId;
import server.identity.ConnectionIdentityRegistry;

import java.net.InetSocketAddress;
import java.util.Objects;
import java.util.function.Supplier;

public final class EphemeralIdentityLifecycleListener implements ServerEventListener {
    private final ConnectionIdentityRegistry identities;
    private final Supplier<OwnerId> identifiers;
    private final ServerEventListener delegate;

    public EphemeralIdentityLifecycleListener(
            ConnectionIdentityRegistry identities,
            ServerEventListener delegate
    ) {
        this(identities, OwnerId::create, delegate);
    }

    EphemeralIdentityLifecycleListener(
            ConnectionIdentityRegistry identities,
            Supplier<OwnerId> identifiers,
            ServerEventListener delegate
    ) {
        this.identities = Objects.requireNonNull(identities, "identities");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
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
        identities.authenticate(connection.id(),
                Objects.requireNonNull(identifiers.get(), "generated player identifier"));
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
