package server.action;

import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import server.concurrent.AuthoritativeMatchCoordinator;
import server.concurrent.CommandExecution;
import server.concurrent.PreparedMatchResult;
import server.identity.ConnectionIdentity;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;
import server.validation.AuthenticatedAction;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class ServerActionService<S> {
    private static final Set<String> RESERVED_IDENTITY_ARGUMENTS = Set.of(
            "playerid", "ownerid", "connectionid", "authenticatedplayerid"
    );
    private final ConnectionIdentityRegistry identities;
    private final ServerActionRegistry<S> actions;
    private final AuthoritativeMatchCoordinator<S, OutboundMessage> coordinator;
    private final MessageFactory messages;

    public ServerActionService(
            ConnectionIdentityRegistry identities,
            ServerActionRegistry<S> actions,
            AuthoritativeMatchCoordinator<S, OutboundMessage> coordinator
    ) {
        this(identities, actions, coordinator, new MessageFactory());
    }

    public ServerActionService(
            ConnectionIdentityRegistry identities,
            ServerActionRegistry<S> actions,
            AuthoritativeMatchCoordinator<S, OutboundMessage> coordinator,
            MessageFactory messages
    ) {
        this.identities = Objects.requireNonNull(identities, "identities");
        this.actions = Objects.requireNonNull(actions, "actions");
        this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public CommandExecution<ActionDecision> handle(
            ConnectionId connectionId,
            MessageEnvelope<ActionRequest> request
    ) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(request, "request");
        return coordinator.execute((state, revision) -> process(state, connectionId, request));
    }

    private PreparedMatchResult<ActionDecision, OutboundMessage> process(
            S state,
            ConnectionId connectionId,
            MessageEnvelope<ActionRequest> request
    ) {
        Optional<ConnectionIdentity> identity = identities.find(connectionId);
        if (identity.isEmpty() || !identities.isCurrent(identity.orElseThrow())) {
            return rejected(connectionId, request, new ActionRejection(
                    ActionValidationCode.AUTHENTICATION_REQUIRED,
                    "Authentication is required before sending game actions."));
        }
        Optional<String> forgedArgument = request.payload().arguments().keySet().stream()
                .filter(ServerActionService::isReservedIdentityArgument)
                .findFirst();
        if (forgedArgument.isPresent()) {
            return rejected(connectionId, request, new ActionRejection(
                    ActionValidationCode.FORGED_IDENTITY,
                    "Player identity is derived from the authenticated connection and cannot be supplied by the client.",
                    Map.of("argument", forgedArgument.orElseThrow())));
        }
        Optional<ServerActionDefinition<S>> definition = actions.find(request.payload().action());
        if (definition.isEmpty()) {
            return rejected(connectionId, request, new ActionRejection(
                    ActionValidationCode.UNKNOWN_ACTION,
                    "Unsupported action: " + request.payload().action(),
                    Map.of("action", request.payload().action())));
        }
        AuthenticatedAction action = new AuthenticatedAction(identity.orElseThrow(), request);
        Optional<ActionRejection> rejection = definition.orElseThrow().validate(state, action);
        if (rejection.isPresent()) return rejected(connectionId, request, rejection.orElseThrow());
        ActionMutationResult mutation = definition.orElseThrow().execute(state, action);
        ActionAccepted accepted = new ActionAccepted(mutation.resultCode(), mutation.details());
        ArrayList<OutboundMessage> outbound = new ArrayList<>();
        outbound.add(new OutboundMessage(connectionId, messages.actionResponse(request,
                new ActionResponse(request.payload().action(), mutation.resultCode(), mutation.details()))));
        outbound.addAll(mutation.notifications());
        return mutation.stateChanged()
                ? PreparedMatchResult.changed(accepted, outbound)
                : PreparedMatchResult.unchanged(accepted, outbound);
    }

    private PreparedMatchResult<ActionDecision, OutboundMessage> rejected(
            ConnectionId connectionId,
            MessageEnvelope<ActionRequest> request,
            ActionRejection rejection
    ) {
        ErrorResponse error = new ErrorResponse(rejection.code().name(), rejection.message(),
                rejection.code() == ActionValidationCode.AUTHENTICATION_REQUIRED, rejection.details());
        OutboundMessage outbound = new OutboundMessage(connectionId, messages.error(request, error));
        return PreparedMatchResult.unchanged(new ActionRejected(rejection), java.util.List.of(outbound));
    }

    private static boolean isReservedIdentityArgument(String argument) {
        String canonical = Objects.requireNonNull(argument, "argument")
                .toLowerCase(Locale.ROOT)
                .replace("_", "")
                .replace("-", "");
        return RESERVED_IDENTITY_ARGUMENTS.contains(canonical);
    }
}
