package client.network;

import org.junit.jupiter.api.Test;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.StateUpdateBroadcast;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientInboundEventBusTest {
    @Test
    void listenerFailureIsIsolatedAndSubscriptionCanBeClosedIdempotently() {
        ClientInboundEventBus events = new ClientInboundEventBus();
        AtomicInteger delivered = new AtomicInteger();
        events.subscribe(message -> {
            throw new IllegalStateException("test listener failure");
        });
        ClientEventSubscription subscription = events.subscribe(message -> delivered.incrementAndGet());
        MessageEnvelope<StateUpdateBroadcast> message = new MessageFactory().stateUpdate(
                new StateUpdateBroadcast(1, "TEST", Map.of("turn", "1")));

        events.onMessage(message);
        subscription.close();
        subscription.close();
        events.onMessage(message);

        assertEquals(1, delivered.get());
        assertEquals(1, events.subscriberCount());
    }
}
