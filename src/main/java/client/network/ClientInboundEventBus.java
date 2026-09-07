package client.network;

import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ClientInboundEventBus implements ClientInboundMessageListener {
    private final CopyOnWriteArrayList<ClientInboundMessageListener> listeners = new CopyOnWriteArrayList<>();

    public ClientEventSubscription subscribe(ClientInboundMessageListener listener) {
        ClientInboundMessageListener subscriber = Objects.requireNonNull(listener, "listener");
        listeners.add(subscriber);
        AtomicBoolean subscribed = new AtomicBoolean(true);
        return () -> {
            if (subscribed.compareAndSet(true, false)) listeners.remove(subscriber);
        };
    }

    @Override
    public void onMessage(MessageEnvelope<? extends ProtocolMessage> message) {
        MessageEnvelope<? extends ProtocolMessage> event = Objects.requireNonNull(message, "message");
        for (ClientInboundMessageListener listener : listeners) {
            try {
                listener.onMessage(event);
            } catch (RuntimeException ignored) {
            }
        }
    }

    public int subscriberCount() {
        return listeners.size();
    }
}
