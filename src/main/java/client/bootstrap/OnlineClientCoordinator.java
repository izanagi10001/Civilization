package client.bootstrap;

import client.controller.LobbyController;
import client.controller.ChatController;
import client.controller.ChatUiActions;
import client.controller.LobbyEntryMode;
import client.controller.LobbyUiActions;
import client.controller.MatchUiActions;
import client.controller.OnlineConnectionIntent;
import client.controller.RemoteActionController;
import client.controller.SessionController;
import client.chat.ChatStateStore;
import client.combat.BattleReportView;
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
import client.session.ResumeCredentials;
import protocol.json.MessageCodec;
import protocol.message.ErrorResponse;
import protocol.message.ActionResponse;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendResponse;
import protocol.message.LobbyCommandResponse;
import protocol.message.MessageId;
import protocol.message.SessionResumeResponse;
import protocol.message.BattleReportBroadcast;
import view.multiplayer.MultiplayerMessageListener;
import view.multiplayer.OnlineWindow;
import view.multiplayer.SwingInboundMessageDispatcher;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.Objects;
import java.util.Optional;

final class OnlineClientCoordinator implements LobbyUiActions, MatchUiActions, ChatUiActions {
    private static final int MAXIMUM_RECONNECT_ATTEMPTS = 3;
    private final OnlineWindow window;
    private long generation;
    private OnlineConnectionIntent pendingIntent;
    private TcpClient client;
    private LobbyController lobbies;
    private LobbyStateStore lobbyStates;
    private ClientStateStore matchStates;
    private ChatStateStore chatStates;
    private RemoteActionController matchActions;
    private ChatController chat;
    private SessionController sessions;
    private ClientEventSubscription inboundSubscription;
    private ResumeCredentials resumeCredentials;
    private Timer reconnectTimer;
    private int reconnectAttempts;
    private boolean resumePending;
    private boolean reconnectScheduled;

    OnlineClientCoordinator() {
        window = new OnlineWindow(this::connect, this, this, this, this::shutdown);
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

    @Override
    public SendReceipt attackHex(String attackerUnitId, int targetRow, int targetColumn) {
        return matchActions == null ? unavailable() : matchActions.submit("ATTACK_HEX",
                java.util.Map.of("attackerUnitId", attackerUnitId,
                        "targetRow", String.valueOf(targetRow),
                        "targetColumn", String.valueOf(targetColumn)));
    }

    @Override
    public SendReceipt declareWar(String targetPlayerId) {
        return matchActions == null ? unavailable() : matchActions.submit("DECLARE_WAR",
                java.util.Map.of("targetPlayerId", targetPlayerId));
    }

    @Override
    public SendReceipt requestAlliance(String targetPlayerId) {
        return submitDiplomacyTarget("REQUEST_ALLIANCE", targetPlayerId);
    }

    @Override
    public SendReceipt acceptAlliance(String allianceRequestId) {
        return submitAllianceResponse("ACCEPT_ALLIANCE", allianceRequestId);
    }

    @Override
    public SendReceipt rejectAlliance(String allianceRequestId) {
        return submitAllianceResponse("REJECT_ALLIANCE", allianceRequestId);
    }

    @Override
    public SendReceipt breakAlliance(String targetPlayerId) {
        return submitDiplomacyTarget("BREAK_ALLIANCE", targetPlayerId);
    }

    @Override
    public SendReceipt createTradeOffer(
            String targetPlayerId,
            java.util.Map<String, Integer> offeredResources,
            java.util.Map<String, Integer> requestedResources
    ) {
        if (matchActions == null) return unavailable();
        java.util.LinkedHashMap<String, String> arguments = new java.util.LinkedHashMap<>();
        arguments.put("targetPlayerId", targetPlayerId);
        offeredResources.forEach((resource, amount) ->
                arguments.put("offer." + resource, String.valueOf(amount)));
        requestedResources.forEach((resource, amount) ->
                arguments.put("request." + resource, String.valueOf(amount)));
        return matchActions.submit("CREATE_TRADE_OFFER", arguments);
    }

    @Override
    public SendReceipt acceptTradeOffer(String tradeOfferId) {
        return submitTradeResponse("ACCEPT_TRADE_OFFER", tradeOfferId);
    }

    @Override
    public SendReceipt rejectTradeOffer(String tradeOfferId) {
        return submitTradeResponse("REJECT_TRADE_OFFER", tradeOfferId);
    }

    @Override
    public SendReceipt cancelTradeOffer(String tradeOfferId) {
        return submitTradeResponse("CANCEL_TRADE_OFFER", tradeOfferId);
    }

    @Override
    public SendReceipt sendChat(String text) {
        if (text != null && text.trim().startsWith("/")) {
            return matchActions == null ? unavailable()
                    : matchActions.submit("CHEAT_COMMAND", java.util.Map.of("command", text.trim()));
        }
        return chat == null ? unavailable() : chat.sendChat(text);
    }

    @Override
    public SendReceipt buildApothecary(String builderId) {
        return submitProduction("BUILD_APOTHECARY", java.util.Map.of("builderId", builderId));
    }

    @Override
    public SendReceipt queueItem(String buildingId, String itemType) {
        return submitProduction("QUEUE_ITEM", java.util.Map.of(
                "buildingId", buildingId, "itemType", itemType));
    }

    @Override
    public SendReceipt useItem(String itemId, String unitId, int targetRow, int targetColumn) {
        return submitProduction("USE_ITEM", java.util.Map.of(
                "itemId", itemId, "unitId", unitId,
                "targetRow", String.valueOf(targetRow),
                "targetColumn", String.valueOf(targetColumn)));
    }

    @Override
    public SendReceipt buildBuilding(String builderId, String buildingType) {
        return submitProduction("BUILD_BUILDING", java.util.Map.of(
                "builderId", builderId, "buildingType", buildingType));
    }

    @Override
    public SendReceipt queueUnit(String unitType) {
        return submitProduction("QUEUE_UNIT", java.util.Map.of("unitType", unitType));
    }

    @Override
    public SendReceipt queueTechnology(String technologyType) {
        return submitProduction("QUEUE_TECHNOLOGY", java.util.Map.of("technologyType", technologyType));
    }

    @Override
    public SendReceipt queueTownHallUpgrade() {
        return submitProduction("QUEUE_TOWN_HALL_UPGRADE", java.util.Map.of());
    }

    @Override
    public SendReceipt stationWorker(String workerId, String buildingId) {
        return submitProduction("STATION_WORKER", java.util.Map.of(
                "workerId", workerId, "buildingId", buildingId));
    }

    private SendReceipt submitProduction(String action, java.util.Map<String, String> arguments) {
        return matchActions == null ? unavailable() : matchActions.submit(action, arguments);
    }

    private SendReceipt submitDiplomacyTarget(String action, String targetPlayerId) {
        return matchActions == null ? unavailable() : matchActions.submit(action,
                java.util.Map.of("targetPlayerId", targetPlayerId));
    }

    private SendReceipt submitAllianceResponse(String action, String allianceRequestId) {
        return matchActions == null ? unavailable() : matchActions.submit(action,
                java.util.Map.of("allianceRequestId", allianceRequestId));
    }

    private SendReceipt submitTradeResponse(String action, String tradeOfferId) {
        return matchActions == null ? unavailable() : matchActions.submit(action,
                java.util.Map.of("tradeOfferId", tradeOfferId));
    }

    private void connect(OnlineConnectionIntent intent) {
        requireEdt();
        closeSession();
        pendingIntent = Objects.requireNonNull(intent, "intent");
        lobbyStates = new LobbyStateStore();
        matchStates = new ClientStateStore();
        chatStates = new ChatStateStore();
        reconnectAttempts = 0;
        openTransport(false);
    }

    private void openTransport(boolean resume) {
        requireEdt();
        if (pendingIntent == null || lobbyStates == null || matchStates == null) return;
        long sessionGeneration = ++generation;
        ClientInboundEventBus inbound = new ClientInboundEventBus();
        SwingInboundMessageDispatcher dispatcher = new SwingInboundMessageDispatcher(
                matchStates, lobbyStates, new ScopedMessageListener(sessionGeneration));
        inboundSubscription = inbound.subscribe(dispatcher);
        client = new TcpClient(TcpClientConfiguration.defaults(pendingIntent.host(), pendingIntent.port()),
                new MessageCodec(), new ScopedNetworkListener(sessionGeneration), inbound);
        lobbies = new LobbyController(client);
        matchActions = new RemoteActionController(client);
        chat = new ChatController(client);
        sessions = new SessionController(client);
        resumePending = resume;
        if (resume) window.showMatchMessage("Reconnecting to the authoritative server...", false);
        else window.showConnecting(pendingIntent.host() + ":" + pendingIntent.port());
        client.start();
    }

    private void handleConnectionState(
            long sessionGeneration,
            ClientConnectionState previous,
            ClientConnectionState current
    ) {
        onEdt(() -> {
            if (!isCurrent(sessionGeneration)) return;
            if (current == ClientConnectionState.CONNECTED) enterServerSession();
            if (current == ClientConnectionState.CLOSED && previous != ClientConnectionState.CLOSING) {
                recoverOrReport("The server closed the connection.");
            }
        });
    }

    private void handleFailure(long sessionGeneration, ClientNetworkFailure failure) {
        onEdt(() -> {
            if (!isCurrent(sessionGeneration)) return;
            recoverOrReport(failure.code() + ": " + failure.detail());
        });
    }

    private void enterServerSession() {
        requireEdt();
        if (resumePending && resumeCredentials != null && sessions != null) {
            SendReceipt receipt = sessions.resume(resumeCredentials);
            if (!receipt.accepted()) recoverOrReport(receipt.detail());
            return;
        }
        enterLobby();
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
        ResumeCredentials.from(response.result()).ifPresent(credentials -> resumeCredentials = credentials);
        if ("LOBBY_LEFT".equals(response.resultCode())) {
            closeSession();
            window.showConnection();
            return;
        }
        window.showLobbyMessage(humanize(response.resultCode()), false);
    }

    private void handleSessionResume(long sessionGeneration, SessionResumeResponse response) {
        if (!isCurrent(sessionGeneration)) return;
        resumePending = false;
        reconnectAttempts = 0;
        window.showMatchMessage(humanize(response.resultCode()), false);
    }

    private void handleChatMessage(long sessionGeneration, ChatMessageBroadcast message) {
        if (!isCurrent(sessionGeneration) || chatStates == null || !chatStates.apply(message)) return;
        window.renderChat(chatStates.messages());
    }

    private void handleChatResponse(long sessionGeneration, ChatSendResponse response) {
        if (!isCurrent(sessionGeneration)) return;
        if (!"CHAT_SENT".equals(response.resultCode())) {
            window.showMatchMessage(humanize(response.resultCode()), true);
        }
    }

    private void handleBattleReport(long sessionGeneration, BattleReportBroadcast report) {
        if (!isCurrent(sessionGeneration)) return;
        window.showBattleReport(BattleReportView.from(report));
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
        if (resumePending) {
            resumePending = false;
            window.showConnectionError(error.message());
            return;
        }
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

    private void recoverOrReport(String failure) {
        requireEdt();
        if (!canReconnect()) {
            window.showConnectionError(failure);
            return;
        }
        if (reconnectScheduled) return;
        if (reconnectAttempts >= MAXIMUM_RECONNECT_ATTEMPTS) {
            window.showConnectionError("Reconnect failed after " + MAXIMUM_RECONNECT_ATTEMPTS
                    + " attempts. " + failure);
            return;
        }
        reconnectScheduled = true;
        reconnectAttempts++;
        window.showMatchMessage("Connection lost. Reconnect attempt " + reconnectAttempts + " of "
                + MAXIMUM_RECONNECT_ATTEMPTS + "...", true);
        reconnectTimer = new Timer(1_000, event -> {
            reconnectScheduled = false;
            closeTransport();
            openTransport(true);
        });
        reconnectTimer.setRepeats(false);
        reconnectTimer.start();
    }

    private boolean canReconnect() {
        return pendingIntent != null && resumeCredentials != null && matchStates != null
                && matchStates.current().isPresent();
    }

    private void closeTransport() {
        generation++;
        if (inboundSubscription != null) inboundSubscription.close();
        if (client != null) client.close();
        inboundSubscription = null;
        client = null;
        lobbies = null;
        matchActions = null;
        chat = null;
        sessions = null;
    }

    private void closeSession() {
        if (reconnectTimer != null) reconnectTimer.stop();
        reconnectTimer = null;
        reconnectScheduled = false;
        closeTransport();
        if (lobbyStates != null) lobbyStates.clear();
        if (matchStates != null) matchStates.clear();
        if (chatStates != null) chatStates.clear();
        lobbyStates = null;
        matchStates = null;
        chatStates = null;
        pendingIntent = null;
        resumeCredentials = null;
        resumePending = false;
        reconnectAttempts = 0;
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
        public void onSessionResumeResponse(
                SessionResumeResponse response,
                Optional<MessageId> correlation
        ) {
            handleSessionResume(sessionGeneration, response);
        }

        @Override
        public void onChatSendResponse(ChatSendResponse response, Optional<MessageId> correlation) {
            handleChatResponse(sessionGeneration, response);
        }

        @Override
        public void onChatMessage(ChatMessageBroadcast message) {
            handleChatMessage(sessionGeneration, message);
        }

        @Override
        public void onBattleReport(BattleReportBroadcast report) {
            handleBattleReport(sessionGeneration, report);
        }

        @Override
        public void onError(ErrorResponse error, Optional<MessageId> correlation) {
            handleServerError(sessionGeneration, error);
        }
    }
}
