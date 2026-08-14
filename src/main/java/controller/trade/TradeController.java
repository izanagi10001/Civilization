package controller.trade;

import model.buildings.Bazaar;
import model.buildings.Building;
import model.buildings.TradingPost;
import model.entity.EntityId;
import model.game.GameState;
import model.trade.BazaarTradeTier;
import model.trade.TradeOffer;
import model.trade.TradeResult;
import model.trade.TradeService;
import model.trade.TradeStrategyRegistry;
import model.trade.strategy.TradeStrategy;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.resources.ResourceType;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class TradeController {
    private final GameState state;
    private final TradeService tradeService;

    public TradeController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
        this.tradeService = new TradeService();
    }

    public TradeAvailability getBazaarAvailability(EntityId bazaarId) {
        Building building = state.findBuilding(bazaarId).orElse(null);
        if (!(building instanceof Bazaar bazaar)) {
            return TradeAvailability.unavailable("The selected building is not a Bazaar.");
        }
        if (!bazaar.isActive()) return TradeAvailability.unavailable("This Bazaar has been destroyed.");
        if (!state.isPlayerOwned(bazaar)) {
            return TradeAvailability.unavailable("Only a player-owned Bazaar can be used.");
        }
        return ledgerAvailability(bazaar.getId());
    }

    public TradeAvailability getTradingPostAvailability(EntityId tradingPostId) {
        Building building = state.findBuilding(tradingPostId).orElse(null);
        if (!(building instanceof TradingPost post)) {
            return TradeAvailability.unavailable("The selected building is not a Trading Post.");
        }
        if (!post.isActive()) return TradeAvailability.unavailable("This Trading Post has been destroyed.");
        if (post.getCurrentHex() == null || !post.getCurrentHex().isInsideBorder()) {
            return TradeAvailability.unavailable("A Trading Post can be used only after its hex joins your territory.");
        }
        return ledgerAvailability(post.getId());
    }

    public TradeAvailability getTribeAvailability(EntityId tribeId) {
        Tribe tribe = state.findTribe(tribeId).orElse(null);
        if (tribe == null) return TradeAvailability.unavailable("The selected tribe does not exist.");
        if (tribe.isDefeated()) return TradeAvailability.unavailable("A defeated tribe cannot trade.");
        if (!tribe.isDiscovered()) return TradeAvailability.unavailable("This tribe has not been discovered.");
        if (tribe.getType() == TribeType.WARRIOR) {
            return TradeAvailability.unavailable("The Warrior Tribe does not offer resource trade.");
        }
        if (tribe.getRelationScore() < 20 || !tribe.getRelationState().allowsTrade()) {
            return TradeAvailability.unavailable("Trade requires a Friendly or Allied relation of at least 20.");
        }
        return ledgerAvailability(tribe.getId());
    }

    public List<ResourceType> getBazaarOfferedResources(BazaarTradeTier tier) {
        return orderedResources(TradeStrategyRegistry.forBazaar(Objects.requireNonNull(tier, "tier"))
                .getOfferedResources());
    }

    public List<ResourceType> getBazaarRequestedResources(BazaarTradeTier tier) {
        return orderedResources(TradeStrategyRegistry.forBazaar(Objects.requireNonNull(tier, "tier"))
                .getRequestedResources());
    }

    public List<ResourceType> getTradingPostOfferedResources() {
        return orderedResources(TradeStrategyRegistry.forTradingPost().getOfferedResources());
    }

    public List<ResourceType> getTradingPostRequestedResources() {
        return orderedResources(TradeStrategyRegistry.forTradingPost().getRequestedResources());
    }

    public List<ResourceType> getTribeOfferedResources(EntityId tribeId) {
        TradeStrategy strategy = tribeStrategy(tribeId);
        return strategy == null ? List.of() : orderedResources(strategy.getOfferedResources());
    }

    public List<ResourceType> getTribeRequestedResources(EntityId tribeId) {
        TradeStrategy strategy = tribeStrategy(tribeId);
        return strategy == null ? List.of() : orderedResources(strategy.getRequestedResources());
    }

    public TradeResult previewBazaar(EntityId bazaarId, BazaarTradeTier tier, TradeOffer offer) {
        TradeAvailability availability = getBazaarAvailability(bazaarId);
        if (!availability.available()) return TradeResult.rejected(availability.message());
        if (tier == null) return TradeResult.rejected("A Bazaar trade level must be selected.");
        return tradeService.validate(state, TradeStrategyRegistry.forBazaar(tier), offer, globalTradeBonus());
    }

    public TradeResult tradeAtBazaar(EntityId bazaarId, BazaarTradeTier tier, TradeOffer offer) {
        TradeAvailability availability = getBazaarAvailability(bazaarId);
        if (!availability.available()) return TradeResult.rejected(availability.message());
        if (tier == null) return TradeResult.rejected("A Bazaar trade level must be selected.");
        return tradeService.execute(state, bazaarId, "Bazaar", TradeStrategyRegistry.forBazaar(tier), offer,
                globalTradeBonus());
    }

    public TradeResult previewTradingPost(EntityId tradingPostId, TradeOffer offer) {
        TradeAvailability availability = getTradingPostAvailability(tradingPostId);
        if (!availability.available()) return TradeResult.rejected(availability.message());
        return tradeService.validate(state, TradeStrategyRegistry.forTradingPost(), offer, globalTradeBonus());
    }

    public TradeResult tradeAtTradingPost(EntityId tradingPostId, TradeOffer offer) {
        TradeAvailability availability = getTradingPostAvailability(tradingPostId);
        if (!availability.available()) return TradeResult.rejected(availability.message());
        return tradeService.execute(state, tradingPostId, "Trading Post",
                TradeStrategyRegistry.forTradingPost(), offer, globalTradeBonus());
    }

    public TradeResult previewTribe(EntityId tribeId, TradeOffer offer) {
        TradeAvailability availability = getTribeAvailability(tribeId);
        if (!availability.available()) return TradeResult.rejected(availability.message());
        Tribe tribe = state.findTribe(tribeId).orElseThrow();
        return tradeService.validate(state, TradeStrategyRegistry.forTribe(tribe.getType()), offer,
                tribeTradeBonus(tribe));
    }

    public TradeResult tradeWithTribe(EntityId tribeId, TradeOffer offer) {
        TradeAvailability availability = getTribeAvailability(tribeId);
        if (!availability.available()) return TradeResult.rejected(availability.message());
        Tribe tribe = state.findTribe(tribeId).orElseThrow();
        return tradeService.execute(state, tribeId, tribe.getName(), TradeStrategyRegistry.forTribe(tribe.getType()),
                offer, tribeTradeBonus(tribe));
    }

    private TradeAvailability ledgerAvailability(EntityId targetId) {
        return state.getTradeLedger().canTrade(targetId, state.getCurrentTurn())
                ? TradeAvailability.available("Trade is available this Turn.")
                : TradeAvailability.unavailable("This target has already completed a trade this Turn.");
    }

    private int globalTradeBonus() {
        return state.getGlobalTradeRateBonusPercent();
    }

    private int tribeTradeBonus(Tribe tribe) {
        return globalTradeBonus() + tribe.getTradeRateBonusPercent();
    }

    private TradeStrategy tribeStrategy(EntityId tribeId) {
        Tribe tribe = state.findTribe(tribeId).orElse(null);
        if (tribe == null || tribe.getType() == TribeType.WARRIOR) return null;
        return TradeStrategyRegistry.forTribe(tribe.getType());
    }

    private List<ResourceType> orderedResources(java.util.Set<ResourceType> resources) {
        return resources.stream()
                .sorted(Comparator.comparingInt(this::resourceOrder))
                .toList();
    }

    private int resourceOrder(ResourceType resource) {
        return switch (resource) {
            case FOOD -> 0;
            case WOOD -> 1;
            case STONE -> 2;
            case IRON -> 3;
            case ANIMAL -> 4;
            case NONE -> 5;
        };
    }
}
