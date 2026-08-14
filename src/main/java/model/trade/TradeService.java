package model.trade;

import model.entity.EntityId;
import model.game.GameState;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.resources.Inventory;
import model.resources.Treasury;
import model.trade.strategy.TradeStrategy;

import java.util.Map;
import java.util.Objects;

public final class TradeService {
    public TradeResult preview(TradeStrategy strategy, TradeOffer offer, int bonusRatePercent) {
        try {
            return TradeResult.completed("Trade quote prepared.",
                    Objects.requireNonNull(strategy, "strategy").quote(offer, bonusRatePercent));
        } catch (IllegalArgumentException | NullPointerException failure) {
            return TradeResult.rejected(failure.getMessage() == null ? "Invalid trade offer." : failure.getMessage());
        }
    }

    public TradeResult validate(GameState state, TradeStrategy strategy, TradeOffer offer, int bonusRatePercent) {
        Objects.requireNonNull(state, "state");
        TradeResult preview = preview(strategy, offer, bonusRatePercent);
        if (!preview.successful()) return preview;
        TradeQuote quote = preview.quote();
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        if (!treasury.canAfford(Map.of(quote.offeredResource(), quote.offeredAmount()))) {
            return TradeResult.rejected("The treasury does not contain enough of the offered resource.");
        }
        Inventory destination = treasury.getInventory(quote.requestedResource());
        if ((long) destination.getAmount() + quote.receivedAmount() > destination.getMaxCapacity()) {
            return TradeResult.rejected("The requested resource inventory does not have enough free capacity.");
        }
        return TradeResult.completed("Trade is ready.", quote);
    }

    public TradeResult execute(GameState state, EntityId targetId, String targetName,
                               TradeStrategy strategy, TradeOffer offer, int bonusRatePercent) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(targetId, "targetId");
        if (!state.getTradeLedger().canTrade(targetId, state.getCurrentTurn())) {
            return TradeResult.rejected("This target has already completed a trade this Turn.");
        }
        TradeResult validation = validate(state, strategy, offer, bonusRatePercent);
        if (!validation.successful()) return validation;
        TradeQuote quote = validation.quote();
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        if (!treasury.spend(Map.of(quote.offeredResource(), quote.offeredAmount()))) {
            return TradeResult.rejected("The trade could not reserve the offered resource.");
        }
        treasury.addResource(quote.requestedResource(), quote.receivedAmount());
        if (!state.getTradeLedger().recordTrade(targetId, state.getCurrentTurn())) {
            treasury.consumeResource(quote.requestedResource(), quote.receivedAmount());
            treasury.refund(Map.of(quote.offeredResource(), quote.offeredAmount()));
            return TradeResult.rejected("The trade target became unavailable.");
        }
        String name = targetName == null || targetName.isBlank() ? "Trade target" : targetName;
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.TRADE_COMPLETED, name + " traded " + quote.offeredAmount() + " "
                + quote.offeredResource() + " for " + quote.receivedAmount() + " "
                + quote.requestedResource() + "."));
        return TradeResult.completed("Trade completed successfully.", quote);
    }
}
