package model.trade.strategy;

import model.resources.ResourceType;

import java.io.Serial;
import java.util.Set;

public final class FarmerTribeTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public FarmerTribeTradeStrategy() {
        super("Farmer Tribe", 75, 0, Set.of(ResourceType.FOOD));
    }
}
