package client.controller;

import client.network.SendReceipt;

import java.util.Map;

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

    default SendReceipt requestAlliance(String targetPlayerId) {
        return unavailable("Diplomacy is unavailable");
    }

    default SendReceipt acceptAlliance(String allianceRequestId) {
        return unavailable("Diplomacy is unavailable");
    }

    default SendReceipt rejectAlliance(String allianceRequestId) {
        return unavailable("Diplomacy is unavailable");
    }

    default SendReceipt breakAlliance(String targetPlayerId) {
        return unavailable("Diplomacy is unavailable");
    }

    default SendReceipt createTradeOffer(
            String targetPlayerId,
            Map<String, Integer> offeredResources,
            Map<String, Integer> requestedResources
    ) {
        return unavailable("Player trade is unavailable");
    }

    default SendReceipt acceptTradeOffer(String tradeOfferId) {
        return unavailable("Player trade is unavailable");
    }

    default SendReceipt rejectTradeOffer(String tradeOfferId) {
        return unavailable("Player trade is unavailable");
    }

    default SendReceipt cancelTradeOffer(String tradeOfferId) {
        return unavailable("Player trade is unavailable");
    }

    private static SendReceipt unavailable(String message) {
        return new SendReceipt(protocol.message.MessageId.create(), client.network.SendStatus.CLOSED, 0, message);
    }
}
