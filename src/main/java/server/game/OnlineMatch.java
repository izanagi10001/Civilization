package server.game;

import protocol.message.ActionRequest;
import protocol.message.MessageEnvelope;
import server.action.ActionDecision;
import server.action.ServerActionService;
import server.concurrent.AuthoritativeMatchCoordinator;
import server.concurrent.CommandExecution;
import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;
import server.concurrent.VersionedSnapshot;
import server.identity.ConnectionIdentityRegistry;
import server.network.OutboundMessage;
import server.persistence.MatchSaveCodec;
import server.persistence.MatchSaveData;
import server.persistence.MatchSaveStore;

import java.util.Objects;

public final class OnlineMatch {
    private final AuthoritativeMatchCoordinator<AuthoritativeMatchState, OutboundMessage> coordinator;
    private final ServerActionService<AuthoritativeMatchState> actions;
    private final MatchStateBroadcaster broadcaster;
    private final PostCommitDispatcher<OutboundMessage> dispatcher;
    private final MatchSaveStore saves;
    private final MatchSaveCodec codec;

    public OnlineMatch(
            AuthoritativeMatchState state,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MatchSaveStore saves
    ) {
        AuthoritativeMatchState initial = Objects.requireNonNull(state, "state");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.saves = Objects.requireNonNull(saves, "saves");
        codec = new MatchSaveCodec();
        broadcaster = new MatchStateBroadcaster(Objects.requireNonNull(identities, "identities"));
        coordinator = new AuthoritativeMatchCoordinator<>(initial, initial.revision(), dispatcher);
        actions = new ServerActionService<>(identities,
                new MatchActionRegistryFactory(new ServerMovementService(), broadcaster).create(),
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
