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

    default SendReceipt buildApothecary(String builderId) {
        return unavailable("Apothecary construction is unavailable");
    }

    default SendReceipt queueItem(String buildingId, String itemType) {
        return unavailable("Item production is unavailable");
    }

    default SendReceipt useItem(String itemId, String unitId, int targetRow, int targetColumn) {
        return unavailable("Item use is unavailable");
    }

    default SendReceipt buildBuilding(String builderId, String buildingType) {
        return unavailable("Construction is unavailable");
    }

    default SendReceipt queueUnit(String unitType) {
        return unavailable("Unit production is unavailable");
    }

    default SendReceipt queueTechnology(String technologyType) {
        return unavailable("Research is unavailable");
    }

    default SendReceipt queueTownHallUpgrade() {
        return unavailable("Town Hall upgrades are unavailable");
    }

    default SendReceipt stationWorker(String workerId, String buildingId) {
        return unavailable("Worker assignment is unavailable");
    }

    private static SendReceipt unavailable(String message) {
        return new SendReceipt(protocol.message.MessageId.create(), client.network.SendStatus.CLOSED, 0, message);
    }
}
