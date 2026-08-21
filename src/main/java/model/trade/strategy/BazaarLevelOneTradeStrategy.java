package model.trade.strategy;

import java.io.Serial;

public final class BazaarLevelOneTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public BazaarLevelOneTradeStrategy() {
        super("Bazaar Level 1", 50, 10, allTradeableResources());
    }
}
