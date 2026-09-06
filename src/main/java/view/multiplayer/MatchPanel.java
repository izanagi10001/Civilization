package view.multiplayer;

import client.controller.MatchUiActions;
import client.controller.ChatUiActions;
import client.chat.ChatMessageView;
import client.match.MatchViewState;
import client.network.SendReceipt;
import client.network.SendStatus;
import protocol.message.MessageId;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.Objects;
import java.util.List;
import java.util.stream.Collectors;

public final class MatchPanel extends JPanel {
    private final MatchUiActions actions;
    private final JLabel turn = new JLabel();
    private final JLabel resources = new JLabel();
    private final JLabel health = new JLabel();
    private final JLabel status = new JLabel("Waiting for match state", SwingConstants.CENTER);
    private final JButton endTurn = new JButton("End Turn");
    private final RemoteMapCanvas map;
    private final ChatPanel chatPanel;
    private MatchViewState state;

    public MatchPanel(MatchUiActions actions) {
        this(actions, text -> new SendReceipt(MessageId.create(), SendStatus.CLOSED, 0,
                "Chat is unavailable"));
    }

    public MatchPanel(MatchUiActions actions, ChatUiActions chatActions) {
        this.actions = Objects.requireNonNull(actions, "actions");
        map = new RemoteMapCanvas(actions, this::showServerMessage);
        chatPanel = new ChatPanel(chatActions);
        setLayout(new BorderLayout(12, 12));
        setBackground(MultiplayerTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        add(header(), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(map);
        scroll.setBorder(BorderFactory.createLineBorder(MultiplayerTheme.SURFACE_LIGHT));
        scroll.getViewport().setBackground(map.getBackground());
        add(scroll, BorderLayout.CENTER);
        add(chatPanel, BorderLayout.EAST);
        add(footer(), BorderLayout.SOUTH);
    }

    public void render(MatchViewState next) {
        state = Objects.requireNonNull(next, "next");
        turn.setText("Round " + state.round() + "  •  "
                + (state.localTurn() ? "YOUR TURN" : state.activeUsername() + "'s turn"));
        turn.setForeground(state.localTurn() ? MultiplayerTheme.SUCCESS : MultiplayerTheme.GOLD);
        resources.setText(state.resources().entrySet().stream()
                .map(entry -> entry.getKey() + " " + entry.getValue())
                .collect(Collectors.joining("   •   ")));
        health.setText("Town Hall  " + state.townHallHp() + " / " + state.townHallMaxHp()
                + (state.starving() ? "   •   STARVING" : ""));
        health.setForeground(state.starving() ? MultiplayerTheme.DANGER : MultiplayerTheme.TEXT);
        endTurn.setEnabled(state.localTurn());
        endTurn.setToolTipText(state.localTurn() ? "Finish your current turn"
                : "Only the active player can end the turn");
        status.setForeground(MultiplayerTheme.MUTED);
        String disconnected = state.players().stream().filter(player -> !player.connected())
                .map(player -> player.username() + " reconnecting").collect(Collectors.joining(", "));
        status.setText("Server revision " + state.revision() + " — "
                + state.reason().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                + (disconnected.isEmpty() ? "" : " — " + disconnected));
        map.render(state);
    }

    public void renderChat(List<ChatMessageView> history) {
        chatPanel.render(history);
    }

    public void showServerMessage(String message, boolean error) {
        status.setForeground(error ? MultiplayerTheme.DANGER : MultiplayerTheme.MUTED);
        status.setText(Objects.requireNonNullElse(message, ""));
    }

    public boolean isEndTurnEnabled() {
        return endTurn.isEnabled();
    }

    public long displayedRevision() {
        return state == null ? -1 : state.revision();
    }

    private JPanel header() {
        JPanel header = new JPanel(new GridLayout(1, 3, 16, 0));
        header.setOpaque(false);
        for (JLabel label : new JLabel[]{turn, resources, health}) {
            label.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 14));
            label.setForeground(MultiplayerTheme.TEXT);
            header.add(label);
        }
        return header;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        status.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 13));
        status.setForeground(MultiplayerTheme.MUTED);
        footer.add(status, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(event -> submit(actions.refreshState()));
        endTurn.addActionListener(event -> submit(actions.endTurn()));
        controls.add(refresh);
        controls.add(endTurn);
        footer.add(controls, BorderLayout.EAST);
        return footer;
    }

    private void submit(SendReceipt receipt) {
        if (!receipt.accepted()) showServerMessage(receipt.detail(), true);
    }
}
