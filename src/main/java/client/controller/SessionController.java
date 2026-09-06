package client.controller;

import client.network.ClientMessageSender;
import client.network.SendReceipt;
import client.session.ResumeCredentials;
import protocol.message.MessageFactory;
import protocol.message.SessionResumeRequest;

import java.util.Objects;

public final class SessionController {
    private final ClientMessageSender sender;
    private final MessageFactory messages;

    public SessionController(ClientMessageSender sender) {
        this(sender, new MessageFactory());
    }

    public SessionController(ClientMessageSender sender, MessageFactory messages) {
        this.sender = Objects.requireNonNull(sender, "sender");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public SendReceipt resume(ResumeCredentials credentials) {
        ResumeCredentials value = Objects.requireNonNull(credentials, "credentials");
        return sender.send(messages.sessionResumeRequest(
                new SessionResumeRequest(value.playerId(), value.token())));
    }
}
