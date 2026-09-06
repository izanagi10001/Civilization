package server.game;

import model.climate.MapPosition;
import model.units.Unit;
import model.entity.OwnerId;
import protocol.message.BattleReportBroadcast;
import server.combat.BattleReportFactory;
import server.combat.PvpCombatEvaluation;
import server.combat.PvpCombatOutcome;
import server.combat.ServerPvpCombatService;
import server.action.ActionMutationResult;
import server.action.ServerActionDefinition;
import server.action.ServerActionRegistry;
import server.validation.ActionPointRule;
import server.validation.ActionRejection;
import server.validation.ActionRule;
import server.validation.ActionValidationCode;
import server.validation.ActiveTurnRule;
import server.validation.AuthenticatedAction;
import server.validation.OwnedEntityRule;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.Clock;
import java.util.ArrayList;

public final class MatchActionRegistryFactory {
    private final ServerMovementService movement;
    private final MatchStateBroadcaster broadcaster;
    private final Clock clock;
    private final ServerPvpCombatService combat;
    private final BattleReportFactory battleReports;

    public MatchActionRegistryFactory(
            ServerMovementService movement,
            MatchStateBroadcaster broadcaster
    ) {
        this(movement, broadcaster, Clock.systemUTC());
    }

    public MatchActionRegistryFactory(
            ServerMovementService movement,
            MatchStateBroadcaster broadcaster,
            Clock clock
    ) {
        this(movement, broadcaster, clock, new ServerPvpCombatService(),
                new BattleReportFactory(clock));
    }

    public MatchActionRegistryFactory(
            ServerMovementService movement,
            MatchStateBroadcaster broadcaster,
            Clock clock,
            ServerPvpCombatService combat,
            BattleReportFactory battleReports
    ) {
        this.movement = java.util.Objects.requireNonNull(movement, "movement");
        this.broadcaster = java.util.Objects.requireNonNull(broadcaster, "broadcaster");
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
        this.combat = java.util.Objects.requireNonNull(combat, "combat");
        this.battleReports = java.util.Objects.requireNonNull(battleReports, "battleReports");
    }

    public ServerActionRegistry<AuthoritativeMatchState> create() {
        return new ServerActionRegistry<>(List.of(
                endTurn(), moveUnit(), declareWar(), attackHex(), requestState()));
    }

    private ActionRule<AuthoritativeMatchState> membershipRule() {
        return (state, action) -> state.players().stream()
                .anyMatch(player -> player.playerId().equals(action.playerId()))
                ? Optional.empty()
                : Optional.of(new ActionRejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                "The authenticated player is not part of this match."));
    }

    private ServerActionDefinition<AuthoritativeMatchState> endTurn() {
        return new ServerActionDefinition<>(MatchActions.END_TURN,
                List.of(membershipRule(), new ActiveTurnRule<>(AuthoritativeMatchState::activePlayerId)),
                (state, action) -> {
                    state.endTurn(action.playerId(), clock.instant());
                    Map<String, String> details = Map.of(
                            "activePlayerId", state.activePlayerId().toString(),
                            "round", String.valueOf(state.round())
                    );
                    return ActionMutationResult.changed("TURN_ENDED", details,
                            broadcaster.afterAction(state, "TURN_ENDED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> moveUnit() {
        ActionRule<AuthoritativeMatchState> destinationRule = this::validateMove;
        return new ServerActionDefinition<>(MatchActions.MOVE_UNIT, List.of(
                membershipRule(),
                new ActiveTurnRule<>(AuthoritativeMatchState::activePlayerId),
                new OwnedEntityRule<>("unitId", AuthoritativeMatchState::findUnitOwner),
                new ActionPointRule<>("unitId", 1, (state, unitId) -> state.findUnit(unitId)
                        .map(Unit::getActionPoints).orElse(0)),
                destinationRule
        ), (state, action) -> {
            Unit unit = state.findUnit(action.argument("unitId").orElseThrow()).orElseThrow();
            MapPosition destination = destination(action).orElseThrow();
            MoveEvaluation evaluation = movement.evaluate(state, action.playerId(), unit,
                    destination.row(), destination.column());
            if (!evaluation.allowed()) throw new IllegalStateException("validated move became invalid");
            if (!movement.move(state, unit, destination.row(), destination.column(),
                    evaluation.actionPointCost())) {
                throw new IllegalStateException("validated unit move failed");
            }
            state.advanceRevision();
            Map<String, String> details = Map.of(
                    "unitId", unit.getId().toString(),
                    "row", String.valueOf(destination.row()),
                    "column", String.valueOf(destination.column()),
                    "actionPointCost", String.valueOf(evaluation.actionPointCost()),
                    "remainingActionPoints", String.valueOf(unit.getActionPoints())
            );
            return ActionMutationResult.changed("UNIT_MOVED", details,
                    broadcaster.afterAction(state, "UNIT_MOVED", action.message()));
        });
    }

    private ServerActionDefinition<AuthoritativeMatchState> requestState() {
        return new ServerActionDefinition<>(MatchActions.REQUEST_STATE, List.of(membershipRule()),
                (state, action) -> ActionMutationResult.unchanged("STATE_REFRESHED", Map.of(
                        "revision", String.valueOf(state.revision()),
                        "matchId", state.id().toString()
                )).withNotifications(broadcaster.forPlayer(
                        state, action.playerId(), "STATE_REFRESHED", action.message())));
    }

    private ServerActionDefinition<AuthoritativeMatchState> declareWar() {
        ActionRule<AuthoritativeMatchState> targetRule = this::validateWarTarget;
        return new ServerActionDefinition<>(MatchActions.DECLARE_WAR,
                List.of(membershipRule(), new ActiveTurnRule<>(AuthoritativeMatchState::activePlayerId), targetRule),
                (state, action) -> {
                    OwnerId target = targetPlayer(action).orElseThrow();
                    if (!state.declareWar(action.playerId(), target)) {
                        throw new IllegalStateException("validated war declaration became invalid");
                    }
                    state.advanceRevision();
                    Map<String, String> details = Map.of(
                            "declarerPlayerId", action.playerId().toString(),
                            "targetPlayerId", target.toString(),
                            "relation", "ENEMY"
                    );
                    return ActionMutationResult.changed("WAR_DECLARED", details,
                            broadcaster.afterAction(state, "WAR_DECLARED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> attackHex() {
        ActionRule<AuthoritativeMatchState> combatRule = (state, action) ->
                combat.evaluate(state, action).rejection();
        return new ServerActionDefinition<>(MatchActions.ATTACK_HEX, List.of(
                membershipRule(),
                new ActiveTurnRule<>(AuthoritativeMatchState::activePlayerId),
                new OwnedEntityRule<>("attackerUnitId", AuthoritativeMatchState::findUnitOwner),
                new ActionPointRule<>("attackerUnitId", 1, (state, unitId) -> state.findUnit(unitId)
                        .map(Unit::getActionPoints).orElse(0)),
                combatRule
        ), (state, action) -> {
            PvpCombatEvaluation evaluation = combat.evaluate(state, action);
            if (!evaluation.allowed()) throw new IllegalStateException("validated combat became invalid");
            PvpCombatOutcome outcome = combat.execute(state, action.playerId(), evaluation);
            BattleReportBroadcast report = battleReports.create(state, action.playerId(), outcome);
            ArrayList<server.network.OutboundMessage> notifications = new ArrayList<>(
                    broadcaster.afterAction(state, "PVP_COMBAT_RESOLVED", action.message()));
            notifications.addAll(broadcaster.battleReport(outcome.defenderPlayerId(), report));
            return ActionMutationResult.changed("PVP_COMBAT_RESOLVED",
                    battleReports.actionDetails(report), notifications);
        });
    }

    private Optional<ActionRejection> validateWarTarget(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<OwnerId> target = targetPlayer(action);
        if (target.isEmpty()) {
            return Optional.of(new ActionRejection(ActionValidationCode.INVALID_ARGUMENT,
                    "targetPlayerId must be a valid player identifier."));
        }
        if (target.orElseThrow().equals(action.playerId())) {
            return Optional.of(new ActionRejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "A player cannot declare war on itself."));
        }
        try {
            state.requirePlayer(target.orElseThrow());
        } catch (IllegalArgumentException exception) {
            return Optional.of(new ActionRejection(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The selected player is not part of this match."));
        }
        if (state.areEnemies(action.playerId(), target.orElseThrow())) {
            return Optional.of(new ActionRejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "These players are already enemies."));
        }
        return Optional.empty();
    }

    private static Optional<OwnerId> targetPlayer(AuthenticatedAction action) {
        try {
            return action.argument("targetPlayerId").map(OwnerId::parse);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private Optional<ActionRejection> validateMove(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<MapPosition> destination = destination(action);
        if (destination.isEmpty()) {
            return Optional.of(new ActionRejection(ActionValidationCode.INVALID_ARGUMENT,
                    "Destination row and column must be valid integers.",
                    Map.of("arguments", "row,column")));
        }
        Unit unit = state.findUnit(action.argument("unitId").orElse("")).orElse(null);
        MoveEvaluation evaluation = movement.evaluate(state, action.playerId(), unit,
                destination.orElseThrow().row(), destination.orElseThrow().column());
        if (evaluation.allowed()) return Optional.empty();
        return Optional.of(new ActionRejection(evaluation.rejectionCode(), evaluation.message(), Map.of(
                "row", String.valueOf(destination.orElseThrow().row()),
                "column", String.valueOf(destination.orElseThrow().column())
        )));
    }

    private static Optional<MapPosition> destination(AuthenticatedAction action) {
        try {
            int row = Integer.parseInt(action.argument("row").orElseThrow());
            int column = Integer.parseInt(action.argument("column").orElseThrow());
            if (row < 0 || column < 0) return Optional.empty();
            return Optional.of(new MapPosition(row, column));
        } catch (NumberFormatException | java.util.NoSuchElementException exception) {
            return Optional.empty();
        }
    }
}
