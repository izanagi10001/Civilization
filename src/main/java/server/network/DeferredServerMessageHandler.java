package server.network;

import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class DeferredServerMessageHandler implements ServerMessageHandler {
    private final AtomicReference<ServerMessageHandler> delegate = new AtomicReference<>();

    public void bind(ServerMessageHandler handler) {
        if (!delegate.compareAndSet(null, Objects.requireNonNull(handler, "handler"))) {
            throw new IllegalStateException("server message handler is already bound");
        }
    }

    @Override
    public void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message)
            throws Exception {
        ServerMessageHandler current = delegate.get();
        if (current == null) throw new IllegalStateException("server message handler is not bound");
        current.handle(connection, message);
    }
}
