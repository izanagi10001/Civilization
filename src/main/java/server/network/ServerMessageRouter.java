package server.network;

import protocol.message.MessageEnvelope;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class ServerMessageRouter implements ServerMessageHandler {
    private final Map<MessageType, ServerMessageHandler> routes;

    public ServerMessageRouter(Map<MessageType, ServerMessageHandler> routes) {
        Objects.requireNonNull(routes, "routes");
        EnumMap<MessageType, ServerMessageHandler> copy = new EnumMap<>(MessageType.class);
        routes.forEach((type, handler) -> copy.put(Objects.requireNonNull(type, "message type"),
                Objects.requireNonNull(handler, "message handler")));
        if (copy.isEmpty()) throw new IllegalArgumentException("at least one message route is required");
        this.routes = Map.copyOf(copy);
    }

    @Override
    public void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message)
            throws Exception {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(message, "message");
        ServerMessageHandler route = routes.get(message.type());
        if (route == null) throw new IllegalArgumentException("No server route for " + message.type());
        route.handle(connection, message);
    }

    public boolean handles(MessageType type) {
        return routes.containsKey(Objects.requireNonNull(type, "type"));
    }
}
