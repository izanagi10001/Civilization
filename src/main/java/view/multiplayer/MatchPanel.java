package view.multiplayer;

import client.controller.MatchUiActions;
import client.controller.ChatUiActions;
import client.chat.ChatMessageView;
import client.combat.BattleReportView;
import client.match.RemotePlayerState;
import client.match.MatchViewState;
import client.network.SendReceipt;
import client.network.SendStatus;
import protocol.message.MessageId;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JComboBox;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Component;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.List;
import java.util.stream.Collectors;

public final class MatchPanel extends JPanel {
    private static final int MAX_PENDING_BATTLE_REPORTS = 12;
    private final MatchUiActions actions;
    private final JLabel turn = new JLabel();
    private final JLabel resources = new JLabel();
    private final JLabel health = new JLabel();
    private final JLabel status = new JLabel("Waiting for match state", SwingConstants.CENTER);
    private final JButton endTurn = new JButton("End Turn");
    private final RemoteMapCanvas map;
    private final ChatPanel chatPanel;
    private final BattleReportPanel battleReportPanel = new BattleReportPanel();
    private final JComboBox<RemotePlayerState> diplomaticTarget = new JComboBox<>();
    private final JButton declareWar = new JButton("Declare War");
    private MatchViewState state;
    private final ArrayDeque<BattleReportView> pendingBattleReports = new ArrayDeque<>();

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
        add(south(), BorderLayout.SOUTH);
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
        rebuildDiplomaticTargets(state);
        status.setForeground(MultiplayerTheme.MUTED);
        String disconnected = state.players().stream().filter(player -> !player.connected())
                .map(player -> player.username() + " reconnecting").collect(Collectors.joining(", "));
        status.setText("Server revision " + state.revision() + " — "
                + state.reason().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                + (disconnected.isEmpty() ? "" : " — " + disconnected));
        map.render(state);
        if (state.localTurn()) {
            while (!pendingBattleReports.isEmpty()) {
                battleReportPanel.render(pendingBattleReports.removeFirst());
            }
        }
    }

    public void renderChat(List<ChatMessageView> history) {
        chatPanel.render(history);
    }

    public void showBattleReport(BattleReportView report) {
        BattleReportView value = Objects.requireNonNull(report, "report");
        if (state != null && state.localTurn()) {
            battleReportPanel.render(value);
            return;
        }
        pendingBattleReports.addLast(value);
        while (pendingBattleReports.size() > MAX_PENDING_BATTLE_REPORTS) {
            pendingBattleReports.removeFirst();
        }
        showServerMessage(pendingBattleReports.size()
                + " battle report(s) will open at the start of your turn.", false);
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

    public String displayedBattleReport() {
        return battleReportPanel.displayedText();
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

    private JPanel south() {
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(battleReportPanel, BorderLayout.CENTER);
        south.add(footer(), BorderLayout.SOUTH);
        return south;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        status.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 13));
        status.setForeground(MultiplayerTheme.MUTED);
        footer.add(status, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);
        diplomaticTarget.setRenderer(new DiplomacyCellRenderer());
        diplomaticTarget.setPreferredSize(new java.awt.Dimension(185, 30));
        diplomaticTarget.addActionListener(event -> updateDeclareWar());
        declareWar.addActionListener(event -> {
            RemotePlayerState target = (RemotePlayerState) diplomaticTarget.getSelectedItem();
            if (target != null) submit(actions.declareWar(target.id()));
        });
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(event -> submit(actions.refreshState()));
        endTurn.addActionListener(event -> submit(actions.endTurn()));
        controls.add(diplomaticTarget);
        controls.add(declareWar);
        controls.add(refresh);
        controls.add(endTurn);
        footer.add(controls, BorderLayout.EAST);
        return footer;
    }

    private void rebuildDiplomaticTargets(MatchViewState match) {
        String selectedId = diplomaticTarget.getSelectedItem() instanceof RemotePlayerState player
                ? player.id() : "";
        diplomaticTarget.removeAllItems();
        match.players().stream().filter(player -> !player.id().equals(match.localPlayerId()))
                .forEach(diplomaticTarget::addItem);
        for (int index = 0; index < diplomaticTarget.getItemCount(); index++) {
            if (diplomaticTarget.getItemAt(index).id().equals(selectedId)) {
                diplomaticTarget.setSelectedIndex(index);
                break;
            }
        }
        updateDeclareWar();
    }

    private void updateDeclareWar() {
        RemotePlayerState target = (RemotePlayerState) diplomaticTarget.getSelectedItem();
        boolean allowed = state != null && state.localTurn() && target != null
                && !"ENEMY".equals(target.relation());
        declareWar.setEnabled(allowed);
        declareWar.setToolTipText(allowed ? "Change this relation to Enemy"
                : "War can only be declared during your turn against a non-enemy player");
    }

    private void submit(SendReceipt receipt) {
        if (!receipt.accepted()) showServerMessage(receipt.detail(), true);
    }

    private static final class DiplomacyCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean focused
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list, value, index, selected, focused);
            if (value instanceof RemotePlayerState player) {
                label.setText(player.username() + " — " + player.relation());
            }
            return label;
        }
    }
}
