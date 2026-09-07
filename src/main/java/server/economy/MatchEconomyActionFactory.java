package server.economy;

import controller.production.ProductionAvailability;
import controller.production.ProductionController;
import model.buildings.Building;
import model.buildings.BuildingType;
import model.buildings.TownHallLevel;
import model.entity.OwnerId;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.UnitType;
import model.units.Worker;
import server.action.ActionMutationResult;
import server.action.ServerActionDefinition;
import server.game.AuthoritativeMatchState;
import server.game.MatchActions;
import server.game.MatchStateBroadcaster;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class MatchEconomyActionFactory {
    private final MatchStateBroadcaster broadcaster;
    private final ServerConstructionService construction = new ServerConstructionService();

    public MatchEconomyActionFactory(MatchStateBroadcaster broadcaster, Clock clock) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        Objects.requireNonNull(clock, "clock");
    }

    public List<ServerActionDefinition<AuthoritativeMatchState>> definitions() {
        return List.of(build(), station(), queue(MatchActions.QUEUE_UNIT),
                queue(MatchActions.QUEUE_TECHNOLOGY), queue(MatchActions.QUEUE_TOWN_HALL_UPGRADE));
    }

    private ServerActionDefinition<AuthoritativeMatchState> build() {
        return new ServerActionDefinition<>(MatchActions.BUILD_BUILDING,
                List.of((state, action) -> construction.constructionFailure(state, action.playerId(),
                        action.argument("builderId").orElse(""),
                        enumValue(BuildingType.class, action.argument("buildingType").orElse("")))),
                (state, action) -> {
                    String builderId = action.argument("builderId").orElseThrow();
                    BuildingType type = BuildingType.valueOf(action.argument("buildingType").orElseThrow());
                    Building building = construction.construct(state, action.playerId(), builderId, type);
                    state.advanceRevision();
                    return ActionMutationResult.changed("BUILDING_CONSTRUCTED", Map.of(
                                    "builderId", builderId, "buildingId", building.getId().toString(),
                                    "buildingType", type.name(), "createdAt", building.getCreatedAt().toString()),
                            broadcaster.afterAction(state, "BUILDING_CONSTRUCTED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> station() {
        return new ServerActionDefinition<>(MatchActions.STATION_WORKER,
                List.of((state, action) -> construction.workerFailure(state, action.playerId(),
                        action.argument("workerId").orElse(""), action.argument("buildingId").orElse(""))),
                (state, action) -> {
                    Worker worker = (Worker) state.findUnit(action.argument("workerId").orElseThrow()).orElseThrow();
                    Building building = construction.findBuilding(state,
                            action.argument("buildingId").orElseThrow()).orElseThrow();
                    if (!building.stationWorker(worker, 1)) throw new IllegalStateException("Validated stationing changed.");
                    state.advanceRevision();
                    return ActionMutationResult.changed("WORKER_STATIONED", Map.of(
                                    "workerId", worker.getId().toString(), "buildingId", building.getId().toString()),
                            broadcaster.afterAction(state, "WORKER_STATIONED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> queue(String actionName) {
        String argument = argumentFor(actionName);
        return new ServerActionDefinition<>(actionName,
                List.of((state, action) -> productionFailure(state, action.playerId(), actionName,
                        action.argument(argument).orElse(""))),
                (state, action) -> {
                    var game = state.requirePlayer(action.playerId()).gameState();
                    ProductionController production = new ProductionController(game);
                    String target = action.argument(argument).orElse("");
                    boolean queued = switch (actionName) {
                        case MatchActions.QUEUE_UNIT -> production.queueUnit(UnitType.valueOf(target));
                        case MatchActions.QUEUE_TECHNOLOGY -> production.queueTechnology(TechnologyType.valueOf(target));
                        case MatchActions.QUEUE_TOWN_HALL_UPGRADE -> production.queueTownHallUpgrade(
                                game.getPlayerTownHall().getLevel().next().orElseThrow());
                        default -> throw new IllegalArgumentException("Unknown production action.");
                    };
                    if (!queued) throw new IllegalStateException("Validated production changed.");
                    state.advanceRevision();
                    return ActionMutationResult.changed("PRODUCTION_QUEUED", Map.of(
                                    "productionAction", actionName, "target", target),
                            broadcaster.forPlayer(state, action.playerId(), "PRODUCTION_QUEUED", action.message()));
                });
    }

    public static Optional<ActionRejection> productionFailure(
            AuthoritativeMatchState match, OwnerId owner, String actionName, String target
    ) {
        Optional<ActionRejection> context = new ServerConstructionService().townHallFailure(match, owner);
        if (context.isPresent()) return context;
        var state = match.requirePlayer(owner).gameState();
        ProductionController production = new ProductionController(state);
        ProductionAvailability availability;
        Map<ResourceType, Integer> cost;
        switch (actionName) {
            case MatchActions.QUEUE_UNIT -> {
                UnitType type = enumValue(UnitType.class, target);
                if (type == null) return failure(ActionValidationCode.INVALID_ARGUMENT, "Unknown unit type.");
                availability = production.getUnitAvailability(type);
                cost = type.getCost();
            }
            case MatchActions.QUEUE_TECHNOLOGY -> {
                TechnologyType type = enumValue(TechnologyType.class, target);
                if (type == null) return failure(ActionValidationCode.INVALID_ARGUMENT, "Unknown technology type.");
                availability = production.getTechnologyAvailability(type);
                cost = type.getCost();
            }
            case MatchActions.QUEUE_TOWN_HALL_UPGRADE -> {
                TownHallLevel level = state.getPlayerTownHall().getLevel().next().orElse(null);
                if (level == null) return failure(ActionValidationCode.ACTION_NOT_PERMITTED,
                        "Town Hall is already at the maximum level.");
                availability = production.getUpgradeAvailability(level);
                cost = level.getUpgradeCost();
            }
            default -> { return failure(ActionValidationCode.INVALID_ARGUMENT, "Unknown production action."); }
        }
        if (availability.available()) return Optional.empty();
        ActionValidationCode code = availability.reason().startsWith("Not enough resources:")
                && !state.getPlayerTownHall().getTreasury().canAfford(cost)
                ? ActionValidationCode.INSUFFICIENT_RESOURCES : ActionValidationCode.ACTION_NOT_PERMITTED;
        return failure(code, availability.reason());
    }

    private static String argumentFor(String action) {
        return switch (action) {
            case MatchActions.QUEUE_UNIT -> "unitType";
            case MatchActions.QUEUE_TECHNOLOGY -> "technologyType";
            default -> "";
        };
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String name) {
        try { return Enum.valueOf(type, name); }
        catch (IllegalArgumentException | NullPointerException exception) { return null; }
    }

    private static Optional<ActionRejection> failure(ActionValidationCode code, String message) {
        return Optional.of(new ActionRejection(code, message));
    }
}
