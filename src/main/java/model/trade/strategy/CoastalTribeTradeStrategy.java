package model.trade.strategy;

import model.resources.ResourceType;

import java.io.Serial;
import java.util.Set;

public final class CoastalTribeTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public CoastalTribeTradeStrategy() {
        super("Coastal Tribe", 75, 0, Set.of(ResourceType.FOOD));
    }
}
