package client.controller;

import client.network.SendReceipt;

public interface LobbyUiActions {
    SendReceipt leave(String lobbyId);

    SendReceipt setReady(String lobbyId, boolean ready);

    SendReceipt selectMap(String lobbyId, String mapId);

    SendReceipt start(String lobbyId);
}
