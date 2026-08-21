package model.trade.strategy;

import java.io.Serial;

public final class BazaarLevelTwoTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public BazaarLevelTwoTradeStrategy() {
        super("Bazaar Level 2", 60, 100, allTradeableResources());
    }
}
