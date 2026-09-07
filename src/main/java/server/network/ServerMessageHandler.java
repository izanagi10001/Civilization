package server.network;

import protocol.message.MessageEnvelope;
import protocol.message.ProtocolMessage;

@FunctionalInterface
public interface ServerMessageHandler {
    void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message) throws Exception;
}
