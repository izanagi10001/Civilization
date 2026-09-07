package client.controller;

import client.network.ClientMessageSender;
import client.network.SendReceipt;
import protocol.message.ActionRequest;
import protocol.message.MessageFactory;

import java.util.Map;
import java.util.Objects;

public final class RemoteActionController {
    private final ClientMessageSender sender;
    private final MessageFactory messages;

    public RemoteActionController(ClientMessageSender sender) {
        this(sender, new MessageFactory());
    }

    public RemoteActionController(ClientMessageSender sender, MessageFactory messages) {
        this.sender = Objects.requireNonNull(sender, "sender");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public SendReceipt submit(String action, Map<String, String> arguments) {
        return submit(new ActionRequest(action, arguments));
    }

    public SendReceipt submit(ActionRequest request) {
        return sender.send(messages.actionRequest(Objects.requireNonNull(request, "request")));
    }
}
