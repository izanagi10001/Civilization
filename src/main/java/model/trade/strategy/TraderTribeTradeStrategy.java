package model.trade.strategy;

import java.io.Serial;

public final class TraderTribeTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public TraderTribeTradeStrategy() {
        super("Trader Tribe", 80, 0, allTradeableResources());
    }
}
