package model.trade;

import model.tribe.TribeType;
import model.trade.strategy.BazaarLevelOneTradeStrategy;
import model.trade.strategy.BazaarLevelThreeTradeStrategy;
import model.trade.strategy.BazaarLevelTwoTradeStrategy;
import model.trade.strategy.CoastalTribeTradeStrategy;
import model.trade.strategy.FarmerTribeTradeStrategy;
import model.trade.strategy.MountainTribeTradeStrategy;
import model.trade.strategy.TradeStrategy;
import model.trade.strategy.TraderTribeTradeStrategy;
import model.trade.strategy.TradingPostTradeStrategy;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class TradeStrategyRegistry {
    private static final Map<BazaarTradeTier, TradeStrategy> BAZAAR_STRATEGIES = createBazaarStrategies();
    private static final Map<TribeType, TradeStrategy> TRIBE_STRATEGIES = createTribeStrategies();
    private static final TradeStrategy TRADING_POST_STRATEGY = new TradingPostTradeStrategy();

    private TradeStrategyRegistry() {
    }

    public static TradeStrategy forBazaar(BazaarTradeTier tier) {
        TradeStrategy strategy = BAZAAR_STRATEGIES.get(Objects.requireNonNull(tier, "tier"));
        if (strategy == null) throw new IllegalArgumentException("Unsupported Bazaar trade tier");
        return strategy;
    }

    public static TradeStrategy forTradingPost() {
        return TRADING_POST_STRATEGY;
    }

    public static TradeStrategy forTribe(TribeType type) {
        TradeStrategy strategy = TRIBE_STRATEGIES.get(Objects.requireNonNull(type, "type"));
        if (strategy == null) throw new IllegalArgumentException("This tribe does not support trade");
        return strategy;
    }

    private static Map<BazaarTradeTier, TradeStrategy> createBazaarStrategies() {
        Map<BazaarTradeTier, TradeStrategy> strategies = new EnumMap<>(BazaarTradeTier.class);
        strategies.put(BazaarTradeTier.LEVEL_ONE, new BazaarLevelOneTradeStrategy());
        strategies.put(BazaarTradeTier.LEVEL_TWO, new BazaarLevelTwoTradeStrategy());
        strategies.put(BazaarTradeTier.LEVEL_THREE, new BazaarLevelThreeTradeStrategy());
        return Map.copyOf(strategies);
    }

    private static Map<TribeType, TradeStrategy> createTribeStrategies() {
        Map<TribeType, TradeStrategy> strategies = new EnumMap<>(TribeType.class);
        strategies.put(TribeType.FARMER, new FarmerTribeTradeStrategy());
        strategies.put(TribeType.MOUNTAIN, new MountainTribeTradeStrategy());
        strategies.put(TribeType.TRADER, new TraderTribeTradeStrategy());
        strategies.put(TribeType.COASTAL, new CoastalTribeTradeStrategy());
        return Map.copyOf(strategies);
    }
}
