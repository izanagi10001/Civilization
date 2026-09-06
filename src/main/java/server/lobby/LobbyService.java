package server.lobby;

import model.entity.OwnerId;
import protocol.message.ErrorResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyCreateRequest;
import protocol.message.LobbyJoinRequest;
import protocol.message.LobbyLeaveRequest;
import protocol.message.LobbyMapSelectionRequest;
import protocol.message.LobbyMessage;
import protocol.message.LobbyPlayerView;
import protocol.message.LobbyReadyRequest;
import protocol.message.LobbyStartRequest;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;
import server.identity.ConnectionIdentity;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.session.PlayerSessionRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class LobbyService {
    private final LobbyDirectory directory;
    private final ConnectionIdentityRegistry identities;
    private final PostCommitDispatcher<OutboundMessage> dispatcher;
    private final MessageFactory messages;
    private final LobbyStartedHandler startedHandler;
    private final PlayerSessionRegistry sessions;

    public LobbyService(
            LobbyDirectory directory,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher
    ) {
        this(directory, identities, dispatcher, new MessageFactory(), LobbyStartedHandler.noop(),
                new PlayerSessionRegistry());
    }

    public LobbyService(
            LobbyDirectory directory,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MessageFactory messages
    ) {
        this(directory, identities, dispatcher, messages, LobbyStartedHandler.noop(),
                new PlayerSessionRegistry());
    }

    public LobbyService(
            LobbyDirectory directory,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MessageFactory messages,
            LobbyStartedHandler startedHandler
    ) {
        this(directory, identities, dispatcher, messages, startedHandler, new PlayerSessionRegistry());
    }

    public LobbyService(
            LobbyDirectory directory,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MessageFactory messages,
            LobbyStartedHandler startedHandler,
            PlayerSessionRegistry sessions
    ) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.identities = Objects.requireNonNull(identities, "identities");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.startedHandler = Objects.requireNonNull(startedHandler, "startedHandler");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
    }

    public LobbyExecution create(
            ConnectionId connectionId,
            MessageEnvelope<LobbyCreateRequest> request
    ) {
        return execute(connectionId, request, "CREATE_LOBBY",
                playerId -> directory.create(playerId, request.payload().username()));
    }

    public LobbyExecution join(
            ConnectionId connectionId,
            MessageEnvelope<LobbyJoinRequest> request
    ) {
        return execute(connectionId, request, "JOIN_LOBBY",
                playerId -> directory.join(parseLobbyId(request.payload().lobbyId()), playerId,
                        request.payload().username()));
    }

    public LobbyExecution leave(
            ConnectionId connectionId,
            MessageEnvelope<LobbyLeaveRequest> request
    ) {
        return execute(connectionId, request, "LEAVE_LOBBY",
                playerId -> directory.leave(parseLobbyId(request.payload().lobbyId()), playerId));
    }

    public LobbyExecution setReady(
            ConnectionId connectionId,
            MessageEnvelope<LobbyReadyRequest> request
    ) {
        return execute(connectionId, request, "SET_READY",
                playerId -> directory.setReady(parseLobbyId(request.payload().lobbyId()), playerId,
                        request.payload().ready()));
    }

    public LobbyExecution selectMap(
            ConnectionId connectionId,
            MessageEnvelope<LobbyMapSelectionRequest> request
    ) {
        return execute(connectionId, request, "SELECT_MAP",
                playerId -> directory.selectMap(parseLobbyId(request.payload().lobbyId()), playerId,
                        request.payload().mapId()));
    }

    public LobbyExecution start(
            ConnectionId connectionId,
            MessageEnvelope<LobbyStartRequest> request
    ) {
        LobbyExecution execution = execute(connectionId, request, "START_LOBBY",
                playerId -> directory.start(parseLobbyId(request.payload().lobbyId()), playerId));
        if (execution.accepted() && "LOBBY_STARTED".equals(execution.code())) {
            startedHandler.onLobbyStarted(execution.snapshot().orElseThrow());
        }
        return execution;
    }

    public DispatchReport disconnect(ConnectionId connectionId) {
        Optional<ConnectionIdentity> identity = currentIdentity(connectionId);
        if (identity.isEmpty()) return DispatchReport.complete(0);
        Optional<LobbyChange> change = directory.disconnect(identity.orElseThrow().playerId());
        if (change.isEmpty() || change.orElseThrow().snapshot().isEmpty()) {
            return DispatchReport.complete(0);
        }
        LobbyChange departure = change.orElseThrow();
        MessageEnvelope<LobbyStateBroadcast> update = messages.lobbyState(
                toBroadcast(departure.snapshot().orElseThrow()));
        return dispatch(outboundFor(departure.recipients(), update));
    }

    private LobbyExecution execute(
            ConnectionId connectionId,
            MessageEnvelope<? extends LobbyMessage> request,
            String command,
            Function<OwnerId, LobbyChange> operation
    ) {
        Objects.requireNonNull(connectionId, "connectionId");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(operation, "operation");
        Optional<ConnectionIdentity> identity = currentIdentity(connectionId);
        if (identity.isEmpty()) {
            return rejected(connectionId, request, LobbyErrorCode.AUTHENTICATION_REQUIRED,
                    "Authentication is required before using a lobby.", Map.of(), true);
        }
        try {
            LobbyChange change = Objects.requireNonNull(
                    operation.apply(identity.orElseThrow().playerId()), "lobby change");
            return accepted(connectionId, identity.orElseThrow().playerId(), request, command, change);
        } catch (LobbyException exception) {
            return rejected(connectionId, request, exception.code(), exception.getMessage(),
                    exception.details(), false);
        }
    }

    private LobbyExecution accepted(
            ConnectionId connectionId,
            OwnerId playerId,
            MessageEnvelope<? extends LobbyMessage> request,
            String command,
            LobbyChange change
    ) {
        Map<String, String> result = new LinkedHashMap<>();
        LobbyConfiguration configuration = directory.configuration();
        result.put("playerId", playerId.toString());
        result.put("minimumPlayers", String.valueOf(configuration.minimumPlayers()));
        result.put("maximumPlayers", String.valueOf(configuration.maximumPlayers()));
        result.put("availableMapIds", configuration.availableMapIds().stream().sorted()
                .collect(java.util.stream.Collectors.joining(",")));
        if ("CREATE_LOBBY".equals(command) || "JOIN_LOBBY".equals(command)) {
            result.put("resumeToken", sessions.issue(playerId).token());
        }
        change.snapshot().ifPresent(snapshot -> {
            result.put("status", snapshot.status().name());
            result.put("playerCount", String.valueOf(snapshot.members().size()));
            snapshot.selectedMapId().ifPresent(mapId -> result.put("selectedMapId", mapId));
        });
        MessageEnvelope<LobbyCommandResponse> response = messages.lobbyCommandResponse(request,
                new LobbyCommandResponse(change.lobbyId().toString(), command, change.resultCode(),
                        change.revision(), result));
        List<OutboundMessage> outbound = new ArrayList<>();
        outbound.add(new OutboundMessage(connectionId, response));
        if (change.stateChanged() && change.snapshot().isPresent()) {
            MessageEnvelope<LobbyStateBroadcast> broadcast = messages.lobbyState(request,
                    toBroadcast(change.snapshot().orElseThrow()));
            outbound.addAll(outboundFor(change.recipients(), broadcast));
        }
        DispatchReport report = dispatch(outbound);
        return new LobbyExecution(true, change.resultCode(), change.revision(), change.snapshot(), report);
    }

    private LobbyExecution rejected(
            ConnectionId connectionId,
            MessageEnvelope<? extends LobbyMessage> request,
            LobbyErrorCode code,
            String message,
            Map<String, String> details,
            boolean retryable
    ) {
        MessageEnvelope<ErrorResponse> error = messages.error(request,
                new ErrorResponse(code.name(), message, retryable, details));
        DispatchReport report = dispatch(List.of(new OutboundMessage(connectionId, error)));
        return new LobbyExecution(false, code.name(), 0, Optional.empty(), report);
    }

    private Optional<ConnectionIdentity> currentIdentity(ConnectionId connectionId) {
        Optional<ConnectionIdentity> identity = identities.find(
                Objects.requireNonNull(connectionId, "connectionId"));
        return identity.filter(identities::isCurrent);
    }

    private List<OutboundMessage> outboundFor(
            List<OwnerId> recipients,
            MessageEnvelope<LobbyStateBroadcast> message
    ) {
        return recipients.stream().map(identities::connectionFor).flatMap(Optional::stream)
                .distinct().map(connectionId -> new OutboundMessage(connectionId, message)).toList();
    }

    private DispatchReport dispatch(List<OutboundMessage> outbound) {
        if (outbound.isEmpty()) return DispatchReport.complete(0);
        try {
            DispatchReport report = Objects.requireNonNull(dispatcher.dispatch(List.copyOf(outbound)),
                    "dispatch report");
            if (report.attempted() != outbound.size()) {
                return DispatchReport.failed(outbound.size(),
                        "Dispatcher reported an incorrect attempted-message count");
            }
            return report;
        } catch (RuntimeException exception) {
            return DispatchReport.failed(outbound.size(), exception.getClass().getSimpleName() + ": "
                    + Objects.requireNonNullElse(exception.getMessage(), "no detail"));
        }
    }

    private static LobbyId parseLobbyId(String value) {
        try {
            return LobbyId.parse(value);
        } catch (IllegalArgumentException exception) {
            throw new LobbyException(LobbyErrorCode.INVALID_LOBBY_ID,
                    "Lobby identifier is invalid.", Map.of("lobbyId", value));
        }
    }

    private static LobbyStateBroadcast toBroadcast(LobbySnapshot snapshot) {
        List<LobbyPlayerView> players = snapshot.members().stream().map(member -> new LobbyPlayerView(
                member.playerId().toString(), member.username(), member.joinedAt(), member.ready(), member.host()))
                .toList();
        return new LobbyStateBroadcast(snapshot.id().toString(), snapshot.revision(), snapshot.status().name(),
                snapshot.createdAt(), snapshot.hostPlayerId().toString(),
                snapshot.selectedMapId().orElse(""), players);
    }
}
