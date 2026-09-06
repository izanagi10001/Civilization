package client.controller;

import client.network.SendReceipt;

public interface MatchUiActions {
    SendReceipt moveUnit(String unitId, int row, int column);

    SendReceipt endTurn();

    SendReceipt refreshState();
}
