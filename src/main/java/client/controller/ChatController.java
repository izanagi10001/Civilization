package client.controller;

import client.network.ClientMessageSender;
import client.network.SendReceipt;
import protocol.message.ChatSendRequest;
import protocol.message.MessageFactory;
import protocol.message.MessageId;
import client.network.SendStatus;

import java.util.Objects;

public final class ChatController implements ChatUiActions {
    private final ClientMessageSender sender;
    private final MessageFactory messages;

    public ChatController(ClientMessageSender sender) {
        this(sender, new MessageFactory());
    }

    public ChatController(ClientMessageSender sender, MessageFactory messages) {
        this.sender = Objects.requireNonNull(sender, "sender");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    @Override
    public SendReceipt sendChat(String text) {
        try {
            return sender.send(messages.chatSendRequest(new ChatSendRequest(text)));
        } catch (IllegalArgumentException exception) {
            return new SendReceipt(MessageId.create(), SendStatus.FAILED, 0, exception.getMessage());
        }
    }
}
