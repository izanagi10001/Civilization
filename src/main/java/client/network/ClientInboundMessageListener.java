package client.network;

import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

@FunctionalInterface
public interface ClientInboundMessageListener {
    void onMessage(MessageEnvelope<? extends ProtocolMessage> message);

    static ClientInboundMessageListener noop() {
        return message -> {
        };
    }
}
