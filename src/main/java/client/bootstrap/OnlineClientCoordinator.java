package client.bootstrap;

import client.controller.LobbyController;
import client.controller.LobbyEntryMode;
import client.controller.LobbyUiActions;
import client.controller.MatchUiActions;
import client.controller.OnlineConnectionIntent;
import client.controller.RemoteActionController;
import client.match.MatchStateParser;
import client.match.MatchViewState;
import client.lobby.LobbyStateStore;
import client.lobby.LobbyViewState;
import client.lobby.LobbyViewStatus;
import client.network.ClientConnectionState;
import client.network.ClientEventSubscription;
import client.network.ClientInboundEventBus;
import client.network.ClientNetworkEventListener;
import client.network.ClientNetworkFailure;
import client.network.SendReceipt;
import client.network.SendStatus;
import client.network.TcpClient;
import client.network.TcpClientConfiguration;
import client.state.ClientStateStore;
import protocol.json.MessageCodec;
import protocol.message.ErrorResponse;
import protocol.message.ActionResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.MessageId;
import view.multiplayer.MultiplayerMessageListener;
import view.multiplayer.OnlineWindow;
import view.multiplayer.SwingInboundMessageDispatcher;

import javax.swing.SwingUtilities;
import java.util.Objects;
import java.util.Optional;

final class OnlineClientCoordinator implements LobbyUiActions, MatchUiActions {
    private final OnlineWindow window;
    private long generation;
    private OnlineConnectionIntent pendingIntent;
    private TcpClient client;
    private LobbyController lobbies;
    private LobbyStateStore lobbyStates;
    private ClientStateStore matchStates;
    private RemoteActionController matchActions;
    private ClientEventSubscription inboundSubscription;

    OnlineClientCoordinator() {
        window = new OnlineWindow(this::connect, this, this, this::shutdown);
    }

    void show() {
        requireEdt();
        window.showConnection();
        window.setVisible(true);
    }

    @Override
    public SendReceipt leave(String lobbyId) {
        return lobbies == null ? unavailable() : lobbies.leave(lobbyId);
    }

    @Override
    public SendReceipt setReady(String lobbyId, boolean ready) {
        return lobbies == null ? unavailable() : lobbies.setReady(lobbyId, ready);
    }

    @Override
    public SendReceipt selectMap(String lobbyId, String mapId) {
        return lobbies == null ? unavailable() : lobbies.selectMap(lobbyId, mapId);
    }

    @Override
    public SendReceipt start(String lobbyId) {
        return lobbies == null ? unavailable() : lobbies.start(lobbyId);
    }

    @Override
    public SendReceipt moveUnit(String unitId, int row, int column) {
        return matchActions == null ? unavailable() : matchActions.submit("MOVE_UNIT", java.util.Map.of(
                "unitId", unitId,
                "row", String.valueOf(row),
                "column", String.valueOf(column)
        ));
    }

    @Override
    public SendReceipt endTurn() {
        return matchActions == null ? unavailable() : matchActions.submit("END_TURN", java.util.Map.of());
    }

    @Override
    public SendReceipt refreshState() {
        return matchActions == null ? unavailable()
                : matchActions.submit("REQUEST_STATE", java.util.Map.of());
    }

    private void connect(OnlineConnectionIntent intent) {
        requireEdt();
        closeSession();
        pendingIntent = Objects.requireNonNull(intent, "intent");
        long sessionGeneration = ++generation;
        ClientInboundEventBus inbound = new ClientInboundEventBus();
        lobbyStates = new LobbyStateStore();
        matchStates = new ClientStateStore();
        SwingInboundMessageDispatcher dispatcher = new SwingInboundMessageDispatcher(
                matchStates, lobbyStates, new ScopedMessageListener(sessionGeneration));
        inboundSubscription = inbound.subscribe(dispatcher);
        client = new TcpClient(TcpClientConfiguration.defaults(intent.host(), intent.port()),
                new MessageCodec(), new ScopedNetworkListener(sessionGeneration), inbound);
        lobbies = new LobbyController(client);
        matchActions = new RemoteActionController(client);
        window.showConnecting(intent.host() + ":" + intent.port());
        client.start();
    }

    private void handleConnectionState(
            long sessionGeneration,
            ClientConnectionState previous,
            ClientConnectionState current
    ) {
        onEdt(() -> {
            if (!isCurrent(sessionGeneration)) return;
            if (current == ClientConnectionState.CONNECTED) enterLobby();
            if (current == ClientConnectionState.CLOSED && previous != ClientConnectionState.CLOSING) {
                window.showConnectionError("The server closed the connection.");
            }
        });
    }

    private void handleFailure(long sessionGeneration, ClientNetworkFailure failure) {
        onEdt(() -> {
            if (!isCurrent(sessionGeneration)) return;
            window.showConnectionError(failure.code() + ": " + failure.detail());
        });
    }

    private void enterLobby() {
        requireEdt();
        if (pendingIntent == null || lobbies == null) return;
        SendReceipt receipt = pendingIntent.mode() == LobbyEntryMode.CREATE
                ? lobbies.create(pendingIntent.username())
                : lobbies.join(pendingIntent.lobbyId(), pendingIntent.username());
        if (!receipt.accepted()) window.showConnectionError(receipt.detail());
    }

    private void handleLobbyState(long sessionGeneration, LobbyViewState state) {
        if (!isCurrent(sessionGeneration)) return;
        if (state.status() == LobbyViewStatus.STARTED) {
            window.showMatchLoading(state);
        } else {
            window.showLobby(state);
        }
    }

    private void handleLobbyCommand(long sessionGeneration, LobbyCommandResponse response) {
        if (!isCurrent(sessionGeneration)) return;
        if ("LOBBY_LEFT".equals(response.resultCode())) {
            closeSession();
            window.showConnection();
            return;
        }
        window.showLobbyMessage(humanize(response.resultCode()), false);
    }

    private void handleMatchState(long sessionGeneration, client.state.ClientState state) {
        if (!isCurrent(sessionGeneration)) return;
        MatchViewState view = new MatchStateParser().parse(state);
        window.showMatch(view);
    }

    private void handleActionResponse(long sessionGeneration, ActionResponse response) {
        if (!isCurrent(sessionGeneration)) return;
        window.showMatchMessage(humanize(response.resultCode()), false);
    }

    private void handleServerError(long sessionGeneration, ErrorResponse error) {
        if (!isCurrent(sessionGeneration)) return;
        String message = error.message();
        if (!error.details().isEmpty()) message += "  " + error.details();
        if (matchStates != null && matchStates.current().isPresent()) {
            window.showMatchMessage(message, true);
        } else if (lobbyStates != null && lobbyStates.current().isPresent()) {
            window.showLobbyMessage(message, true);
        } else {
            window.showConnectionError(message);
        }
    }

    private void closeSession() {
        generation++;
        if (inboundSubscription != null) inboundSubscription.close();
        if (client != null) client.close();
        if (lobbyStates != null) lobbyStates.clear();
        if (matchStates != null) matchStates.clear();
        inboundSubscription = null;
        client = null;
        lobbies = null;
        lobbyStates = null;
        matchStates = null;
        matchActions = null;
        pendingIntent = null;
    }

    private void shutdown() {
        requireEdt();
        closeSession();
        window.dispose();
    }

    private boolean isCurrent(long sessionGeneration) {
        return generation == sessionGeneration;
    }

    private static SendReceipt unavailable() {
        return new SendReceipt(MessageId.create(), SendStatus.CLOSED, 0, "No online server is connected");
    }

    private static String humanize(String token) {
        String text = token.toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static void onEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) action.run();
        else SwingUtilities.invokeLater(action);
    }

    private static void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Online UI lifecycle must run on the Swing EDT");
        }
    }

    private final class ScopedNetworkListener implements ClientNetworkEventListener {
        private final long sessionGeneration;

        private ScopedNetworkListener(long sessionGeneration) {
            this.sessionGeneration = sessionGeneration;
        }

        @Override
        public void onStateChanged(ClientConnectionState previous, ClientConnectionState current) {
            handleConnectionState(sessionGeneration, previous, current);
        }

        @Override
        public void onFailure(ClientNetworkFailure failure) {
            handleFailure(sessionGeneration, failure);
        }
    }

    private final class ScopedMessageListener implements MultiplayerMessageListener {
        private final long sessionGeneration;

        private ScopedMessageListener(long sessionGeneration) {
            this.sessionGeneration = sessionGeneration;
        }

        @Override
        public void onStateChanged(client.state.ClientState state) {
            handleMatchState(sessionGeneration, state);
        }

        @Override
        public void onActionResponse(
                ActionResponse response,
                Optional<MessageId> correlation
        ) {
            handleActionResponse(sessionGeneration, response);
        }

        @Override
        public void onLobbyStateChanged(LobbyViewState state) {
            handleLobbyState(sessionGeneration, state);
        }

        @Override
        public void onLobbyCommandResponse(
                LobbyCommandResponse response,
                Optional<MessageId> correlation
        ) {
            handleLobbyCommand(sessionGeneration, response);
        }

        @Override
        public void onError(ErrorResponse error, Optional<MessageId> correlation) {
            handleServerError(sessionGeneration, error);
        }
    }
}
