package server.game;

import model.entity.OwnerId;
import protocol.message.ActionRequest;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import server.concurrent.DispatchReport;
import server.concurrent.PostCommitDispatcher;
import server.chat.ChatAudience;
import server.identity.ConnectionIdentity;
import server.identity.ConnectionIdentityRegistry;
import server.lobby.LobbySnapshot;
import server.lobby.LobbyStartedHandler;
import server.map.MultiplayerMapCatalog;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.persistence.MatchSaveStore;
import server.session.ReconnectionPolicy;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.time.Clock;

public final class MatchDirectory implements LobbyStartedHandler, AutoCloseable {
    private final Object membershipMonitor = new Object();
    private final MultiplayerMapCatalog maps;
    private final ConnectionIdentityRegistry identities;
    private final PostCommitDispatcher<OutboundMessage> dispatcher;
    private final MatchSaveStore saves;
    private final MessageFactory messages;
    private final AuthoritativeMatchFactory factory;
    private final Clock clock;
    private final ReconnectionPolicy reconnectionPolicy;
    private final ScheduledExecutorService scheduler;
    private final ConcurrentHashMap<String, OnlineMatch> byLobby = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<OwnerId, OnlineMatch> byPlayer = new ConcurrentHashMap<>();

    public MatchDirectory(
            MultiplayerMapCatalog maps,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MatchSaveStore saves
    ) {
        this(maps, identities, dispatcher, saves, new MessageFactory(),
                new AuthoritativeMatchFactory(), Clock.systemUTC(), ReconnectionPolicy.defaults(),
                newScheduler());
    }

    public MatchDirectory(
            MultiplayerMapCatalog maps,
            ConnectionIdentityRegistry identities,
            PostCommitDispatcher<OutboundMessage> dispatcher,
            MatchSaveStore saves,
            MessageFactory messages,
            AuthoritativeMatchFactory factory,
            Clock clock,
            ReconnectionPolicy reconnectionPolicy,
            ScheduledExecutorService scheduler
    ) {
        this.maps = Objects.requireNonNull(maps, "maps");
        this.identities = Objects.requireNonNull(identities, "identities");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.saves = Objects.requireNonNull(saves, "saves");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.factory = Objects.requireNonNull(factory, "factory");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.reconnectionPolicy = Objects.requireNonNull(reconnectionPolicy, "reconnectionPolicy");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public void onLobbyStarted(LobbySnapshot lobby) {
        Objects.requireNonNull(lobby, "lobby");
        OnlineMatch match;
        synchronized (membershipMonitor) {
            if (byLobby.containsKey(lobby.id().toString())) return;
            if (lobby.members().stream().anyMatch(member -> byPlayer.containsKey(member.playerId()))) {
                throw new IllegalStateException("a lobby member already belongs to an online match");
            }
            AuthoritativeMatchState state = factory.create(lobby, maps.prepare(
                    lobby.selectedMapId().orElseThrow(), lobby.members().size()));
            match = new OnlineMatch(state, identities, dispatcher, saves, clock);
            byLobby.put(lobby.id().toString(), match);
            for (var member : lobby.members()) {
                byPlayer.put(member.playerId(), match);
            }
        }
        match.activate();
    }

    public void handle(ConnectionId connectionId, MessageEnvelope<ActionRequest> request) {
        Optional<ConnectionIdentity> identity = identities.find(connectionId).filter(identities::isCurrent);
        if (identity.isEmpty()) {
            reject(connectionId, request, "AUTHENTICATION_REQUIRED",
                    "Authentication is required before sending game actions.", true);
            return;
        }
        Optional<OnlineMatch> match = identity.map(ConnectionIdentity::playerId).map(byPlayer::get);
        if (match.isPresent()) {
            match.orElseThrow().handle(connectionId, request);
            return;
        }
        reject(connectionId, request, "MATCH_NOT_FOUND",
                "The authenticated player is not part of an active match.", false);
    }

    private void reject(
            ConnectionId connectionId,
            MessageEnvelope<ActionRequest> request,
            String code,
            String message,
            boolean retryable
    ) {
        ErrorResponse error = new ErrorResponse(code, message, retryable, Map.of());
        dispatcher.dispatch(List.of(new OutboundMessage(connectionId, messages.error(request, error))));
    }

    public Optional<OnlineMatch> matchForPlayer(OwnerId playerId) {
        return Optional.ofNullable(byPlayer.get(Objects.requireNonNull(playerId, "playerId")));
    }

    public void disconnect(ConnectionId connectionId) {
        identities.find(Objects.requireNonNull(connectionId, "connectionId"))
                .filter(identities::isCurrent)
                .ifPresent(identity -> matchForPlayer(identity.playerId()).ifPresent(match -> {
                    if (!match.disconnect(identity.playerId(), reconnectionPolicy.turnGracePeriod())
                            .stateChanged()) return;
                    if (scheduler.isShutdown()) return;
                    scheduler.schedule(
                            () -> match.expireDisconnectedTurn(identity.playerId(), clock.instant()),
                            reconnectionPolicy.turnGracePeriod().toMillis(), TimeUnit.MILLISECONDS);
                }));
    }

    public boolean containsPlayer(OwnerId playerId) {
        return byPlayer.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    public Optional<ChatAudience> chatAudience(OwnerId playerId) {
        OnlineMatch match = byPlayer.get(Objects.requireNonNull(playerId, "playerId"));
        return match == null ? Optional.empty() : match.chatAudience(playerId);
    }

    public int matchCount() {
        return byLobby.size();
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
    }

    private static ScheduledExecutorService newScheduler() {
        return Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "match-reconnect-deadlines");
            thread.setDaemon(true);
            return thread;
        });
    }
}
