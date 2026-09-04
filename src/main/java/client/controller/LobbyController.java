package client.controller;

import client.network.ClientMessageSender;
import client.network.SendReceipt;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyJoinRequest;
import protocol.message.LobbyLeaveRequest;
import protocol.message.LobbyMapSelectionRequest;
import protocol.message.LobbyReadyRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.MessageFactory;

import java.util.Objects;

public final class LobbyController implements LobbyUiActions {
    private final ClientMessageSender sender;
    private final MessageFactory messages;

    public LobbyController(ClientMessageSender sender) {
        this(sender, new MessageFactory());
    }

    public LobbyController(ClientMessageSender sender, MessageFactory messages) {
        this.sender = Objects.requireNonNull(sender, "sender");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public SendReceipt create(String username) {
        return sender.send(messages.lobbyCreateRequest(new LobbyCreateRequest(username)));
    }

    public SendReceipt join(String lobbyId, String username) {
        return sender.send(messages.lobbyJoinRequest(new LobbyJoinRequest(lobbyId, username)));
    }

    @Override
    public SendReceipt leave(String lobbyId) {
        return sender.send(messages.lobbyLeaveRequest(new LobbyLeaveRequest(lobbyId)));
    }

    @Override
    public SendReceipt setReady(String lobbyId, boolean ready) {
        return sender.send(messages.lobbyReadyRequest(new LobbyReadyRequest(lobbyId, ready)));
    }

    @Override
    public SendReceipt selectMap(String lobbyId, String mapId) {
        return sender.send(messages.lobbyMapSelectionRequest(new LobbyMapSelectionRequest(lobbyId, mapId)));
    }

    @Override
    public SendReceipt start(String lobbyId) {
        return sender.send(messages.lobbyStartRequest(new LobbyStartRequest(lobbyId)));
    }
}
