package server.game;

import model.entity.OwnerId;
import protocol.message.ActionRequest;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.SessionResumeRequest;
import protocol.message.SessionResumeResponse;
import server.action.ActionDecision;
import server.chat.ChatAudience;
import server.action.ServerActionService;
import server.concurrent.AuthoritativeMatchCoordinator;
import server.concurrent.CommandExecution;
import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;
import server.concurrent.PreparedMatchResult;
import server.concurrent.VersionedSnapshot;
import server.identity.ConnectionIdentityRegistry;
import server.network.OutboundMessage;
import server.network.ConnectionId;
import server.persistence.MatchSaveCodec;
import server.persistence.MatchSaveData;
import server.persistence.MatchSaveStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class OnlineMatch {
    private final AuthoritativeMatchCoordinator<AuthoritativeMatchState, OutboundMessage> coordinator;
    private final ServerActionService<AuthoritativeMatchState> actions;
    private final MatchStateBroadcaster broadcaster;
    private final PostCommitDispatcher<OutboundMessage> dispatcher;
    private final MatchSaveStore saves;
    private final MatchSaveCodec codec;
    private final Clock clock;

    public OnlineMatch(
            AuthoritativeMatchState state,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MatchSaveStore saves
    ) {
        this(state, identities, dispatcher, saves, Clock.systemUTC());
    }

    public OnlineMatch(
            AuthoritativeMatchState state,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MatchSaveStore saves,
            Clock clock
    ) {
        AuthoritativeMatchState initial = Objects.requireNonNull(state, "state");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.saves = Objects.requireNonNull(saves, "saves");
        codec = new MatchSaveCodec();
        this.clock = Objects.requireNonNull(clock, "clock");
        broadcaster = new MatchStateBroadcaster(Objects.requireNonNull(identities, "identities"));
        coordinator = new AuthoritativeMatchCoordinator<>(initial, initial.revision(), dispatcher);
        actions = new ServerActionService<>(identities,
                new MatchActionRegistryFactory(new ServerMovementService(), broadcaster, clock).create(),
                coordinator);
    }

    public static OnlineMatch restore(
            MatchSaveData save,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MatchSaveStore saves
    ) {
        return new OnlineMatch(new MatchSaveCodec().decode(save), identities, dispatcher, saves);
    }

    public DispatchReport activate() {
        saveLatest();
        VersionedSnapshot<java.util.List<OutboundMessage>> snapshot = coordinator.snapshot(
                (state, revision) -> broadcaster.initialState(state));
        return dispatcher.dispatch(snapshot.value());
    }

    public CommandExecution<ActionDecision> handle(
            server.network.ConnectionId connectionId,
            MessageEnvelope<ActionRequest> request
    ) {
        CommandExecution<ActionDecision> execution = actions.handle(connectionId, request);
        if (execution.stateChanged()) saveLatest();
        return execution;
    }

    public CommandExecution<Boolean> disconnect(OwnerId playerId, Duration gracePeriod) {
        CommandExecution<Boolean> execution = coordinator.execute((state, revision) -> {
            if (!state.disconnectPlayer(playerId, clock.instant(), gracePeriod)) {
                return PreparedMatchResult.unchanged(false, List.of());
            }
            state.advanceRevision();
            return PreparedMatchResult.changed(true,
                    broadcaster.stateChange(state, "PLAYER_DISCONNECTED"));
        });
        if (execution.stateChanged()) saveLatest();
        return execution;
    }

    public CommandExecution<Boolean> reconnect(
            OwnerId playerId,
            ConnectionId connectionId,
            MessageEnvelope<SessionResumeRequest> request,
            MessageFactory messages
    ) {
        CommandExecution<Boolean> execution = coordinator.execute((state, revision) -> {
            if (!state.reconnectPlayer(playerId)) {
                return PreparedMatchResult.unchanged(false, List.of());
            }
            state.advanceRevision();
            SessionResumeResponse payload = new SessionResumeResponse(playerId.toString(),
                    state.id().toString(), state.revision(), "SESSION_RESUMED");
            ArrayList<OutboundMessage> outbound = new ArrayList<>();
            outbound.add(new OutboundMessage(connectionId,
                    messages.sessionResumeResponse(request, payload)));
            outbound.addAll(broadcaster.stateChange(state, "PLAYER_RECONNECTED"));
            return PreparedMatchResult.changed(true, outbound);
        });
        if (execution.stateChanged()) saveLatest();
        return execution;
    }

    public CommandExecution<Boolean> expireDisconnectedTurn(OwnerId playerId, Instant now) {
        CommandExecution<Boolean> execution = coordinator.execute((state, revision) -> {
            MatchPlayer player = state.requirePlayer(playerId);
            if (!state.activePlayerId().equals(playerId) || !player.reconnectWindowExpired(now)) {
                return PreparedMatchResult.unchanged(false, List.of());
            }
            state.endTurn(playerId, now);
            return PreparedMatchResult.changed(true,
                    broadcaster.stateChange(state, "DISCONNECTED_TURN_SKIPPED"));
        });
        if (execution.stateChanged()) saveLatest();
        return execution;
    }

    public boolean canReconnect(OwnerId playerId) {
        return coordinator.snapshot((state, revision) ->
                !state.requirePlayer(playerId).connected()).value();
    }

    public Optional<ChatAudience> chatAudience(OwnerId sender) {
        return coordinator.snapshot((state, revision) -> {
            MatchPlayer player;
            try {
                player = state.requirePlayer(sender);
            } catch (IllegalArgumentException exception) {
                return Optional.<ChatAudience>empty();
            }
            List<OwnerId> recipients = state.players().stream().filter(MatchPlayer::connected)
                    .map(MatchPlayer::playerId).toList();
            return Optional.of(new ChatAudience("match:" + state.id(), player.username(), recipients));
        }).value();
    }

    public VersionedSnapshot<AuthoritativeMatchState> snapshotCopy() {
        MatchSaveData copy = coordinator.snapshot(codec::encode).value();
        return new VersionedSnapshot<>(copy.revision(), codec.decode(copy));
    }

    public MatchId id() {
        return coordinator.snapshot((state, revision) -> state.id()).value();
    }

    public String lobbyId() {
        return coordinator.snapshot((state, revision) -> state.lobbyId()).value();
    }

    public long revision() {
        return coordinator.currentRevision();
    }

    private void saveLatest() {
        MatchSaveData data = coordinator.snapshot(codec::encode).value();
        saves.save(data);
    }
}
