package view.multiplayer;

import client.controller.LobbyUiActions;
import client.controller.MatchUiActions;
import client.controller.ChatUiActions;
import client.chat.ChatMessageView;
import client.combat.BattleReportView;
import client.match.MatchViewState;
import client.controller.OnlineConnectionIntent;
import client.lobby.LobbyViewState;

import javax.swing.JFrame;
import javax.swing.JPanel;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.List;

public final class OnlineWindow extends JFrame {
    private static final String CONNECTION = "connection";
    private static final String LOBBY = "lobby";
    private static final String MATCH_LOADING = "match-loading";
    private static final String MATCH = "match";
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final ConnectionPanel connectionPanel;
    private final LobbyPanel lobbyPanel;
    private final MatchLoadingPanel matchLoadingPanel = new MatchLoadingPanel();
    private final MatchPanel matchPanel;

    public OnlineWindow(
            Consumer<OnlineConnectionIntent> connectionHandler,
            LobbyUiActions lobbyActions,
            MatchUiActions matchActions,
            ChatUiActions chatActions,
            Runnable closeHandler
    ) {
        super("Civilization VI - Online Multiplayer");
        Runnable onClose = Objects.requireNonNull(closeHandler, "closeHandler");
        connectionPanel = new ConnectionPanel(connectionHandler);
        lobbyPanel = new LobbyPanel(lobbyActions, chatActions);
        matchPanel = new MatchPanel(matchActions, chatActions);
        root.add(connectionPanel, CONNECTION);
        root.add(lobbyPanel, LOBBY);
        root.add(matchLoadingPanel, MATCH_LOADING);
        root.add(matchPanel, MATCH);
        setContentPane(root);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(900, 650));
        setSize(new Dimension(1180, 780));
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                onClose.run();
            }
        });
    }

    public void showConnection() {
        connectionPanel.setBusy(false, "");
        cards.show(root, CONNECTION);
    }

    public void showConnecting(String address) {
        connectionPanel.setBusy(true, "Connecting to " + address + "...");
        cards.show(root, CONNECTION);
    }

    public void showConnectionError(String message) {
        connectionPanel.showError(message);
        cards.show(root, CONNECTION);
    }

    public void showLobby(LobbyViewState state) {
        lobbyPanel.render(state);
        cards.show(root, LOBBY);
    }

    public void showLobbyMessage(String message, boolean error) {
        lobbyPanel.showServerMessage(message, error);
    }

    public void showMatchLoading(LobbyViewState state) {
        matchLoadingPanel.render(state);
        cards.show(root, MATCH_LOADING);
    }

    public void showMatch(MatchViewState state) {
        matchPanel.render(state);
        cards.show(root, MATCH);
    }

    public void showMatchMessage(String message, boolean error) {
        matchPanel.showServerMessage(message, error);
    }

    public void renderChat(List<ChatMessageView> history) {
        lobbyPanel.renderChat(history);
        matchPanel.renderChat(history);
    }

    public void showBattleReport(BattleReportView report) {
        matchPanel.showBattleReport(report);
        cards.show(root, MATCH);
    }
}
