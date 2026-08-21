package model.trade.strategy;

import java.io.Serial;

public final class TradingPostTradeStrategy extends AbstractPercentageTradeStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    public TradingPostTradeStrategy() {
        super("Trading Post", 80, 0, allTradeableResources());
    }
}
