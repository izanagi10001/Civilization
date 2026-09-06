package server.chat;

import protocol.message.ChatSendRequest;
import protocol.message.MessageEnvelope;
import protocol.message.MessageKind;
import protocol.message.MessageType;
import protocol.message.ProtocolMessage;
import server.network.ClientConnection;
import server.network.ServerMessageHandler;

import java.util.Objects;

public final class ChatServerMessageHandler implements ServerMessageHandler {
    private final ChatService chat;

    public ChatServerMessageHandler(ChatService chat) {
        this.chat = Objects.requireNonNull(chat, "chat");
    }

    @Override
    public void handle(ClientConnection connection, MessageEnvelope<? extends ProtocolMessage> message) {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(message, "message");
        if (message.kind() != MessageKind.REQUEST || message.type() != MessageType.CHAT_SEND_REQUEST
                || !(message.payload() instanceof ChatSendRequest request)) {
            throw new IllegalArgumentException("Chat endpoint accepts only chat send requests");
        }
        chat.send(connection.info().id(), cast(message, request));
    }

    private static MessageEnvelope<ChatSendRequest> cast(
            MessageEnvelope<? extends ProtocolMessage> message,
            ChatSendRequest payload
    ) {
        return new MessageEnvelope<>(message.protocolVersion(), message.messageId(), message.correlationId(),
                message.createdAt(), message.kind(), message.type(), payload);
    }
}
