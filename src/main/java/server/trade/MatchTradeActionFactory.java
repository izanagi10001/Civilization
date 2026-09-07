package server.trade;

import model.entity.OwnerId;
import model.resources.ResourceType;
import model.resources.Treasury;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class MatchTradeActionFactory {
    private static final List<ResourceType> RESOURCES = List.of(
            ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON);
    private final MatchStateBroadcaster broadcaster;
    private final Clock clock;
    private final Supplier<TradeOfferId> identifiers;

    public MatchTradeActionFactory(MatchStateBroadcaster broadcaster, Clock clock) {
        this(broadcaster, clock, TradeOfferId::create);
    }

    public MatchTradeActionFactory(
            MatchStateBroadcaster broadcaster,
            Clock clock,
            Supplier<TradeOfferId> identifiers
    ) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
    }

    public List<ServerActionDefinition<AuthoritativeMatchState>> definitions() {
        return List.of(createOffer(), acceptOffer(), rejectOffer(), cancelOffer());
    }

    private ServerActionDefinition<AuthoritativeMatchState> createOffer() {
        return new ServerActionDefinition<>(MatchActions.CREATE_TRADE_OFFER,
                List.of(membershipRule(), activeTurnRule(), this::validateNewOffer),
                (state, action) -> {
                    OwnerId recipient = targetPlayer(action).orElseThrow();
                    TradeTerms terms = parseTerms(action);
                    PlayerTradeOffer offer = new PlayerTradeOffer(
                            Objects.requireNonNull(identifiers.get(), "generated trade offer identifier"),
                            clock.instant(), action.playerId(), recipient,
                            terms.offeredResources(), terms.requestedResources());
                    state.createTradeOffer(offer);
                    state.advanceRevision();
                    return ActionMutationResult.changed("TRADE_OFFER_CREATED", Map.of(
                            "tradeOfferId", offer.id().toString(),
                            "requesterPlayerId", offer.requesterId().toString(),
                            "recipientPlayerId", offer.recipientId().toString(),
                            "offeredResources", summarize(offer.offeredResources()),
                            "requestedResources", summarize(offer.requestedResources()),
                            "createdAt", offer.createdAt().toString()
                    ), forParticipants(state, offer, "TRADE_OFFER_CREATED", action));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> acceptOffer() {
        return new ServerActionDefinition<>(MatchActions.ACCEPT_TRADE_OFFER,
                List.of(membershipRule(), activeTurnRule(), this::validateAccept),
                (state, action) -> {
                    PlayerTradeOffer offer = referencedOffer(state, action).orElseThrow();
                    state.acceptTradeOffer(offer.id(), action.playerId());
                    state.advanceRevision();
                    return ActionMutationResult.changed("TRADE_OFFER_ACCEPTED", Map.of(
                            "tradeOfferId", offer.id().toString(),
                            "requesterPlayerId", offer.requesterId().toString(),
                            "recipientPlayerId", offer.recipientId().toString(),
                            "offeredResources", summarize(offer.offeredResources()),
                            "requestedResources", summarize(offer.requestedResources())
                    ), forParticipants(state, offer, "TRADE_OFFER_ACCEPTED", action));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> rejectOffer() {
        return new ServerActionDefinition<>(MatchActions.REJECT_TRADE_OFFER,
                List.of(membershipRule(), activeTurnRule(), this::validateRecipient),
                (state, action) -> {
                    PlayerTradeOffer offer = referencedOffer(state, action).orElseThrow();
                    state.rejectTradeOffer(offer.id(), action.playerId());
                    state.advanceRevision();
                    return ActionMutationResult.changed("TRADE_OFFER_REJECTED", Map.of(
                            "tradeOfferId", offer.id().toString(),
                            "requesterPlayerId", offer.requesterId().toString(),
                            "recipientPlayerId", offer.recipientId().toString()
                    ), forParticipants(state, offer, "TRADE_OFFER_REJECTED", action));
                });
    }

    private ServerActionDefinition<AuthoritativeMatchState> cancelOffer() {
        return new ServerActionDefinition<>(MatchActions.CANCEL_TRADE_OFFER,
                List.of(membershipRule(), activeTurnRule(), this::validateRequester),
                (state, action) -> {
                    PlayerTradeOffer offer = referencedOffer(state, action).orElseThrow();
                    state.cancelTradeOffer(offer.id(), action.playerId());
                    state.advanceRevision();
                    return ActionMutationResult.changed("TRADE_OFFER_CANCELLED", Map.of(
                            "tradeOfferId", offer.id().toString(),
                            "requesterPlayerId", offer.requesterId().toString(),
                            "recipientPlayerId", offer.recipientId().toString()
                    ), forParticipants(state, offer, "TRADE_OFFER_CANCELLED", action));
                });
    }

    private Optional<ActionRejection> validateNewOffer(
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
                    "A player cannot send a trade offer to itself.");
        }
        if (!state.containsPlayer(target.orElseThrow())) {
            return rejection(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The selected trade recipient is not part of this match.");
        }
        if (state.areEnemies(action.playerId(), target.orElseThrow())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Trade offers cannot be sent between enemies.");
        }
        TradeTerms terms;
        try {
            terms = parseTerms(action);
        } catch (IllegalArgumentException exception) {
            return rejection(ActionValidationCode.INVALID_ARGUMENT, exception.getMessage());
        }
        Treasury requester = treasury(state, action.playerId());
        if (!requester.canAfford(terms.offeredResources())) {
            return rejection(ActionValidationCode.INSUFFICIENT_RESOURCES,
                    "The offered resources are not available for reservation.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateAccept(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<ActionRejection> recipientFailure = validateRecipient(state, action);
        if (recipientFailure.isPresent()) return recipientFailure;
        PlayerTradeOffer offer = referencedOffer(state, action).orElseThrow();
        if (state.areEnemies(offer.requesterId(), offer.recipientId())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Enemies cannot complete a trade.");
        }
        Treasury recipient = treasury(state, offer.recipientId());
        Treasury requester = treasury(state, offer.requesterId());
        if (!recipient.canAfford(offer.requestedResources())) {
            return rejection(ActionValidationCode.INSUFFICIENT_RESOURCES,
                    "You do not have the resources requested by this trade.");
        }
        if (!recipient.canStore(offer.offeredResources())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Your treasury does not have capacity for the offered resources.");
        }
        if (!requester.canStore(offer.requestedResources())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "The requester's treasury does not have capacity for the requested resources.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateRecipient(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<ActionRejection> referenceFailure = validateReference(state, action);
        if (referenceFailure.isPresent()) return referenceFailure;
        if (!referencedOffer(state, action).orElseThrow().recipientId().equals(action.playerId())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Only the recipient can accept or reject this trade offer.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateRequester(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<ActionRejection> referenceFailure = validateReference(state, action);
        if (referenceFailure.isPresent()) return referenceFailure;
        if (!referencedOffer(state, action).orElseThrow().requesterId().equals(action.playerId())) {
            return rejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Only the requester can cancel this trade offer.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> validateReference(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        Optional<TradeOfferId> offerId = tradeOfferId(action);
        if (offerId.isEmpty()) {
            return rejection(ActionValidationCode.INVALID_ARGUMENT,
                    "tradeOfferId must be a valid offer identifier.");
        }
        if (state.tradeOffer(offerId.orElseThrow()).isEmpty()) {
            return rejection(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The selected trade offer does not exist or is no longer pending.");
        }
        return Optional.empty();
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

    private List<OutboundMessage> forParticipants(
            AuthoritativeMatchState state,
            PlayerTradeOffer offer,
            String reason,
            AuthenticatedAction action
    ) {
        ArrayList<OutboundMessage> outbound = new ArrayList<>();
        outbound.addAll(broadcaster.forPlayer(
                state, offer.requesterId(), reason, action.message()));
        outbound.addAll(broadcaster.forPlayer(
                state, offer.recipientId(), reason, action.message()));
        return List.copyOf(outbound);
    }

    private static TradeTerms parseTerms(AuthenticatedAction action) {
        EnumMap<ResourceType, Integer> offered = parseResources(action, "offer.");
        EnumMap<ResourceType, Integer> requested = parseResources(action, "request.");
        if (offered.isEmpty() || requested.isEmpty()) {
            throw new IllegalArgumentException("A trade must offer and request at least one resource.");
        }
        if (offered.keySet().stream().anyMatch(requested::containsKey)) {
            throw new IllegalArgumentException("The same resource cannot be offered and requested.");
        }
        return new TradeTerms(Map.copyOf(offered), Map.copyOf(requested));
    }

    private static EnumMap<ResourceType, Integer> parseResources(
            AuthenticatedAction action,
            String prefix
    ) {
        EnumMap<ResourceType, Integer> resources = new EnumMap<>(ResourceType.class);
        for (ResourceType type : RESOURCES) {
            String raw = action.argument(prefix + type.name()).orElse("0");
            int amount;
            try {
                amount = Integer.parseInt(raw);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(prefix + type.name() + " must be an integer.");
            }
            if (amount < 0) throw new IllegalArgumentException("Trade resource amounts cannot be negative.");
            if (amount > 0) resources.put(type, amount);
        }
        return resources;
    }

    private static Optional<PlayerTradeOffer> referencedOffer(
            AuthoritativeMatchState state,
            AuthenticatedAction action
    ) {
        return tradeOfferId(action).flatMap(state::tradeOffer);
    }

    private static Optional<OwnerId> targetPlayer(AuthenticatedAction action) {
        try {
            return action.argument("targetPlayerId").map(OwnerId::parse);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<TradeOfferId> tradeOfferId(AuthenticatedAction action) {
        try {
            return action.argument("tradeOfferId").map(TradeOfferId::parse);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Treasury treasury(AuthoritativeMatchState state, OwnerId playerId) {
        return state.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
    }

    private static String summarize(Map<ResourceType, Integer> resources) {
        return RESOURCES.stream().filter(resources::containsKey)
                .map(type -> type.name() + ':' + resources.get(type))
                .collect(Collectors.joining(","));
    }

    private static Optional<ActionRejection> rejection(
            ActionValidationCode code,
            String message
    ) {
        return Optional.of(new ActionRejection(code, message));
    }

    private record TradeTerms(
            Map<ResourceType, Integer> offeredResources,
            Map<ResourceType, Integer> requestedResources
    ) {
    }
}
