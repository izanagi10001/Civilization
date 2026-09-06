package server.diplomacy;

import model.entity.OwnerId;
import server.action.ActionMutationResult;
import server.action.ServerActionDefinition;
import server.game.AuthoritativeMatchState;
import server.game.MatchActions;
import server.game.MatchStateBroadcaster;
import server.network.OutboundMessage;
import server.validation.ActionRejection;
import server.validation.ActionRule;
import server.validation.ActionValidationCode;
import server.validation.ActiveTurnRule;
import server.validation.AuthenticatedAction;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class MatchDiplomacyActionFactory {
    private final MatchStateBroadcaster broadcaster;
    private final Clock clock;
    private final Supplier<AllianceRequestId> identifiers;

    public MatchDiplomacyActionFactory(MatchStateBroadcaster broadcaster, Clock clock) {
        this(broadcaster, clock, AllianceRequestId::create);
    }

    public MatchDiplomacyActionFactory(
            MatchStateBroadcaster broadcaster,
            Clock clock,
            Supplier<AllianceRequestId> identifiers
    ) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public List<ServerActionDefinition<AuthoritativeMatchState>> definitions() {
        return List.of(declareWar(), requestAlliance(), acceptAlliance(), rejectAlliance(), breakAlliance());
    }

    private ServerActionDefinition<AuthoritativeMatchState> declareWar() {
        return new ServerActionDefinition<>(MatchActions.DECLARE_WAR,
                List.of(membershipRule(), activeTurnRule(), this::validateWarTarget),
                (state, action) -> {
                    OwnerId target = targetPlayer(action).orElseThrow();
                    if (!state.declareWar(action.playerId(), target)) {
                        throw new IllegalStateException("validated war declaration became invalid");
                    }
                    state.advanceRevision();
                    return ActionMutationResult.changed("WAR_DECLARED", Map.of(
                            "declarerPlayerId", action.playerId().toString(),
                            "targetPlayerId", target.toString(),
                            "relation", PlayerRelationStatus.ENEMY.name()
                    ), broadcaster.afterAction(state, "WAR_DECLARED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> requestAlliance() {
        return new ServerActionDefinition<>(MatchActions.REQUEST_ALLIANCE,
                List.of(membershipRule(), activeTurnRule(), this::validateAllianceTarget),
                (state, action) -> {
                    OwnerId target = targetPlayer(action).orElseThrow();
                    AllianceRequest request = new AllianceRequest(
                            Objects.requireNonNull(identifiers.get(), "generated alliance request identifier"),
                            clock.instant(), action.playerId(), target);
                    state.requestAlliance(request);
                    state.advanceRevision();
                    return ActionMutationResult.changed("ALLIANCE_REQUESTED", Map.of(
                            "allianceRequestId", request.id().toString(),
                            "requesterPlayerId", request.requesterId().toString(),
                            "recipientPlayerId", request.recipientId().toString(),
                            "createdAt", request.createdAt().toString()
                    ), forParticipants(state, request, "ALLIANCE_REQUESTED", action));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> acceptAlliance() {
        return new ServerActionDefinition<>(MatchActions.ACCEPT_ALLIANCE,
                List.of(membershipRule(), activeTurnRule(), this::validateAllianceResponse),
                (state, action) -> {
                    AllianceRequest request = allianceRequest(state, action).orElseThrow();
                    if (!state.acceptAlliance(request.id(), action.playerId())) {
                        throw new IllegalStateException("validated alliance acceptance became invalid");
                    }
                    state.advanceRevision();
                    return ActionMutationResult.changed("ALLIANCE_ACCEPTED", Map.of(
                            "allianceRequestId", request.id().toString(),
                            "firstPlayerId", request.requesterId().toString(),
                            "secondPlayerId", request.recipientId().toString(),
                            "relation", PlayerRelationStatus.ALLIED.name()
                    ), broadcaster.afterAction(state, "ALLIANCE_ACCEPTED", action.message()));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> rejectAlliance() {
        return new ServerActionDefinition<>(MatchActions.REJECT_ALLIANCE,
                List.of(membershipRule(), activeTurnRule(), this::validateAllianceResponse),
                (state, action) -> {
                    AllianceRequest request = allianceRequest(state, action).orElseThrow();
                    state.rejectAlliance(request.id(), action.playerId());
                    state.advanceRevision();
                    return ActionMutationResult.changed("ALLIANCE_REJECTED", Map.of(
                            "allianceRequestId", request.id().toString(),
                            "requesterPlayerId", request.requesterId().toString(),
                            "recipientPlayerId", request.recipientId().toString()
                    ), forParticipants(state, request, "ALLIANCE_REJECTED", action));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> breakAlliance() {
        return new ServerActionDefinition<>(MatchActions.BREAK_ALLIANCE,
                List.of(membershipRule(), this::validateAllianceBreak),
                (state, action) -> {
                    OwnerId target = targetPlayer(action).orElseThrow();
                    if (!state.breakAlliance(action.playerId(), target)) {
                        throw new IllegalStateException("validated alliance break became invalid");
                    }
                    state.advanceRevision();
                    return ActionMutationResult.changed("ALLIANCE_BROKEN", Map.of(
                            "actorPlayerId", action.playerId().toString(),
                            "targetPlayerId", target.toString(),
                            "relation", PlayerRelationStatus.NEUTRAL.name()
                    ), broadcaster.afterAction(state, "ALLIANCE_BROKEN", action.message()));
                });
    }

    private ActionRule<AuthoritativeMatchState> membershipRule() {
        return (state, action) -> state.containsPlayer(action.playerId())
                ? Optional.empty()
                : rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                "The authenticated player is not part of this match.");
    }

    private ActiveTurnRule<AuthoritativeMatchState> activeTurnRule() {
        return new ActiveTurnRule<>(AuthoritativeMatchState::activePlayerId);
    }

    private Optional<ActionRejection> validateWarTarget(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<ActionRejection> invalid = validateTarget(state, action);
        if (invalid.isPresent()) return invalid;
        OwnerId target = targetPlayer(action).orElseThrow();
        if (state.areEnemies(action.playerId(), target)) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "These players are already enemies.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateAllianceTarget(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<ActionRejection> invalid = validateTarget(state, action);
        if (invalid.isPresent()) return invalid;
        OwnerId target = targetPlayer(action).orElseThrow();
        if (state.areAllied(action.playerId(), target)) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "These players are already allied.");
        }
        if (state.hasPendingAllianceBetween(action.playerId(), target)) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "An alliance request is already pending between these players.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateAllianceResponse(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<AllianceRequestId> requestId = requestId(action);
        if (requestId.isEmpty()) {
            return rejection(ActionValidationCode.INVALID_ARGUMENT,
                    "allianceRequestId must be a valid request identifier.");
        }
        Optional<AllianceRequest> request = state.allianceRequest(requestId.orElseThrow());
        if (request.isEmpty()) {
            return rejection(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The selected alliance request does not exist.");
        }
        if (!request.orElseThrow().recipientId().equals(action.playerId())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Only the recipient can answer an alliance request.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateAllianceBreak(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<ActionRejection> invalid = validateTarget(state, action);
        if (invalid.isPresent()) return invalid;
        OwnerId target = targetPlayer(action).orElseThrow();
        if (!state.areAllied(action.playerId(), target)) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "These players do not have an alliance to break.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateTarget(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<OwnerId> target = targetPlayer(action);
        if (target.isEmpty()) {
            return rejection(ActionValidationCode.INVALID_ARGUMENT,
                    "targetPlayerId must be a valid player identifier.");
        }
        if (target.orElseThrow().equals(action.playerId())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "A player cannot target itself in diplomacy.");
        }
        if (!state.containsPlayer(target.orElseThrow())) {
            return rejection(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The selected player is not part of this match.");
        }
        return Optional.empty();
    }

    private List<OutboundMessage> forParticipants(
            AuthoritativeMatchState state,
            AllianceRequest request,
            String reason,
            AuthenticatedAction action
    ) {
        ArrayList<OutboundMessage> outbound = new ArrayList<>();
        outbound.addAll(broadcaster.forPlayer(
                state, request.requesterId(), reason, action.message()));
        outbound.addAll(broadcaster.forPlayer(
                state, request.recipientId(), reason, action.message()));
        return List.copyOf(outbound);
    }

    private static Optional<AllianceRequest> allianceRequest(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        return requestId(action).flatMap(state::allianceRequest);
    }

    private static Optional<OwnerId> targetPlayer(AuthenticatedAction action) {
        try {
            return action.argument("targetPlayerId").map(OwnerId::parse);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<AllianceRequestId> requestId(AuthenticatedAction action) {
        try {
            return action.argument("allianceRequestId").map(AllianceRequestId::parse);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<ActionRejection> rejection(
            ActionValidationCode code,
            String message
    ) {
        return Optional.of(new ActionRejection(code, message));
    }
}
