package server.network;

import java.net.InetSocketAddress;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class DeferredServerEventListener implements ServerEventListener {
    private final AtomicReference<ServerEventListener> delegate = new AtomicReference<>();

    public void bind(ServerEventListener listener) {
        if (!delegate.compareAndSet(null, Objects.requireNonNull(listener, "listener"))) {
            throw new IllegalStateException("server event listener is already bound");
        }
    }

    @Override
    public void onServerStarted(InetSocketAddress address) {
        current().onServerStarted(address);
    }

    @Override
    public void onServerStopped() {
        current().onServerStopped();
    }

    @Override
    public void onClientConnected(ConnectionInfo connection) {
        current().onClientConnected(connection);
    }

    @Override
    public void onClientDisconnected(ConnectionInfo connection, ConnectionTermination termination) {
        current().onClientDisconnected(connection, termination);
    }

    @Override
    public void onServerFailure(String operation, Throwable failure) {
        current().onServerFailure(operation, failure);
    }

    private ServerEventListener current() {
        ServerEventListener current = delegate.get();
        if (current == null) throw new IllegalStateException("server event listener is not bound");
        return current;
    }
}
