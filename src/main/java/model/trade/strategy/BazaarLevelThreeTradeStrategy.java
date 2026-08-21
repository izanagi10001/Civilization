package model.trade.strategy;

import java.io.Serial;

public final class BazaarLevelThreeTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public BazaarLevelThreeTradeStrategy() {
        super("Bazaar Level 3", 70, 500, allTradeableResources());
    }
}
