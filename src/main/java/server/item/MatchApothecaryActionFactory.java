package server.item;

import model.buildings.Apothecary;
import model.item.ConsumableItemType;
import server.action.ActionMutationResult;
import server.action.ServerActionDefinition;
import server.game.AuthoritativeMatchState;
import server.game.MatchActions;
import server.game.MatchStateBroadcaster;
import server.validation.AuthenticatedAction;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MatchApothecaryActionFactory {
    private final MatchStateBroadcaster broadcaster;
    private final Clock clock;
    private final ServerApothecaryService service = new ServerApothecaryService();

    public MatchApothecaryActionFactory(MatchStateBroadcaster broadcaster, Clock clock) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public List<ServerActionDefinition<AuthoritativeMatchState>> definitions() {
        return List.of(construct(), queue(), useItem());
    }

    private ServerActionDefinition<AuthoritativeMatchState> useItem() {
        ServerItemUseService itemUse = new ServerItemUseService();
        return new ServerActionDefinition<>(MatchActions.USE_ITEM,
                List.of((state, action) -> itemUse.failure(state, action.playerId(),
                        action.argument("itemId").orElse(""), action.argument("unitId").orElse(""),
                        action.argument("targetRow").orElse(""), action.argument("targetColumn").orElse(""))),
                (state, action) -> {
                    var item = itemUse.use(state, action.playerId(),
                            action.argument("itemId").orElseThrow(), action.argument("unitId").orElseThrow(),
                            action.argument("targetRow").orElse(""), action.argument("targetColumn").orElse(""));
                    state.advanceRevision();
                    return ActionMutationResult.changed("ITEM_USED", Map.of(
                                    "itemId", item.getId().toString(), "itemType", item.getType().name(),
                                    "unitId", action.argument("unitId").orElseThrow()),
                            broadcaster.afterAction(state, "ITEM_USED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> construct() {
        return new ServerActionDefinition<>(MatchActions.BUILD_APOTHECARY,
                List.of((state, action) -> service.constructionFailure(
                        state, action.playerId(), action.argument("builderId").orElse(""))),
                (state, action) -> {
                    Apothecary building = service.construct(state, action.playerId(),
                            action.argument("builderId").orElseThrow());
                    state.advanceRevision();
                    return ActionMutationResult.changed("APOTHECARY_BUILT", Map.of(
                            "buildingId", building.getId().toString(),
                            "createdAt", building.getCreatedAt().toString()),
                            broadcaster.afterAction(state, "APOTHECARY_BUILT", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> queue() {
        return new ServerActionDefinition<>(MatchActions.QUEUE_ITEM,
                List.of((state, action) -> service.productionFailure(
                        state, action.playerId(), action.argument("buildingId").orElse(""), itemType(action))),
                (state, action) -> {
                    Apothecary building = service.queue(state, action.playerId(),
                            action.argument("buildingId").orElseThrow(), itemType(action), clock.instant());
                    var order = building.getProductionQueue().activeOrder().orElseThrow();
                    state.advanceRevision();
                    return ActionMutationResult.changed("ITEM_PRODUCTION_QUEUED", Map.of(
                            "buildingId", building.getId().toString(),
                            "orderId", order.getId().toString(),
                            "createdAt", order.getCreatedAt().toString(),
                            "itemType", order.getItemType().name(),
                            "turnsRemaining", String.valueOf(order.getTurnsRemaining())),
                            broadcaster.forPlayer(state, action.playerId(),
                                    "ITEM_PRODUCTION_QUEUED", action.message()));
                });
    }

    private static ConsumableItemType itemType(AuthenticatedAction action) {
        try {
            return ConsumableItemType.valueOf(action.argument("itemType").orElse(""));
        } catch (IllegalArgumentException invalidType) {
            return null;
        }
    }
}
