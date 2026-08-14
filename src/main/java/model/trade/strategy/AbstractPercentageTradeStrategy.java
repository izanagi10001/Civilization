package model.trade.strategy;

import model.resources.ResourceType;
import model.trade.TradeOffer;
import model.trade.TradeQuote;

import java.io.Serial;
import java.util.EnumSet;
import java.util.Set;

public abstract class AbstractPercentageTradeStrategy implements TradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final Set<ResourceType> TRADEABLE_RESOURCES = EnumSet.of(
            ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON);

    private final String displayName;
    private final int baseRatePercent;
    private final int fixedOfferedAmount;
    private final Set<ResourceType> requestedResources;

    protected AbstractPercentageTradeStrategy(String displayName, int baseRatePercent,
                                              int fixedOfferedAmount, Set<ResourceType> requestedResources) {
        if (displayName == null || displayName.isBlank() || baseRatePercent <= 0 || baseRatePercent > 100
                || fixedOfferedAmount < 0 || requestedResources == null || requestedResources.isEmpty()) {
            throw new IllegalArgumentException("Invalid trade strategy");
        }
        this.displayName = displayName;
        this.baseRatePercent = baseRatePercent;
        this.fixedOfferedAmount = fixedOfferedAmount;
        this.requestedResources = Set.copyOf(requestedResources);
    }

    @Override
    public final TradeQuote quote(TradeOffer offer, int bonusRatePercent) {
        if (offer == null) throw new IllegalArgumentException("A trade offer is required");
        if (bonusRatePercent < 0) throw new IllegalArgumentException("Trade bonus cannot be negative");
        if (!getOfferedResources().contains(offer.offeredResource())
                || !TRADEABLE_RESOURCES.contains(offer.requestedResource())) {
            throw new IllegalArgumentException("Only Food, Wood, Stone, and Iron can be traded");
        }
        if (offer.offeredResource() == offer.requestedResource()) {
            throw new IllegalArgumentException("Offered and requested resources must differ");
        }
        if (offer.offeredAmount() <= 0) throw new IllegalArgumentException("Offered amount must be positive");
        if (fixedOfferedAmount > 0 && offer.offeredAmount() != fixedOfferedAmount) {
            throw new IllegalArgumentException("This trade requires exactly " + fixedOfferedAmount + " units");
        }
        if (!requestedResources.contains(offer.requestedResource())) {
            throw new IllegalArgumentException("This target does not provide the requested resource");
        }
        int effectiveRate = Math.min(100, baseRatePercent + bonusRatePercent);
        int receivedAmount = (int) Math.floor(offer.offeredAmount() * effectiveRate / 100.0);
        if (receivedAmount <= 0) throw new IllegalArgumentException("The offered amount produces no return");
        return new TradeQuote(offer.offeredResource(), offer.requestedResource(), offer.offeredAmount(),
                receivedAmount, baseRatePercent, effectiveRate);
    }

    @Override public final int getBaseRatePercent() { return baseRatePercent; }
    @Override public final String getDisplayName() { return displayName; }
    @Override public final Set<ResourceType> getOfferedResources() { return Set.copyOf(TRADEABLE_RESOURCES); }
    @Override public final Set<ResourceType> getRequestedResources() { return Set.copyOf(requestedResources); }

    protected static Set<ResourceType> allTradeableResources() {
        return EnumSet.copyOf(TRADEABLE_RESOURCES);
    }
}
