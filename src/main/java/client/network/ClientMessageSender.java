package client.network;

import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

@FunctionalInterface
public interface ClientMessageSender {
    SendReceipt send(MessageEnvelope<? extends ProtocolMessage> message);
}
