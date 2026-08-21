package model.trade.strategy;

import model.resources.ResourceType;

import java.io.Serial;
import java.util.Set;

public final class MountainTribeTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public MountainTribeTradeStrategy() {
        super("Mountain Tribe", 75, 0, Set.of(ResourceType.STONE, ResourceType.IRON));
    }
}
