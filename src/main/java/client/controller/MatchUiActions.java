package client.controller;

import client.network.SendReceipt;

public interface MatchUiActions {
    SendReceipt moveUnit(String unitId, int row, int column);

    SendReceipt endTurn();

    SendReceipt refreshState();

    default SendReceipt attackHex(String attackerUnitId, int targetRow, int targetColumn) {
        return unavailable("PvP combat is unavailable");
    }

    default SendReceipt declareWar(String targetPlayerId) {
        return unavailable("Diplomacy is unavailable");
    }

    private static SendReceipt unavailable(String message) {
        return new SendReceipt(protocol.message.MessageId.create(), client.network.SendStatus.CLOSED, 0, message);
    }
}
