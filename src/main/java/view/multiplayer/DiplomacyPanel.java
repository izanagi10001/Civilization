package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchViewState;
import client.match.RemoteAllianceRequest;
import client.match.RemotePlayerState;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.Objects;
import java.util.function.Consumer;

public final class DiplomacyPanel extends JPanel {
    private final MatchUiActions actions;
    private final Consumer<SendReceipt> receiptHandler;
    private final JComboBox<RemotePlayerState> target = new JComboBox<>();
    private final JComboBox<RemoteAllianceRequest> incoming = new JComboBox<>();
    private final JButton declareWar = new JButton("Declare War");
    private final JButton requestAlliance = new JButton("Request Alliance");
    private final JButton breakAlliance = new JButton("Break Alliance");
    private final JButton acceptAlliance = new JButton("Accept");
    private final JButton rejectAlliance = new JButton("Reject");
    private final JLabel relation = new JLabel("Select a player");
    private MatchViewState state;

    public DiplomacyPanel(MatchUiActions actions, Consumer<SendReceipt> receiptHandler) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.receiptHandler = Objects.requireNonNull(receiptHandler, "receiptHandler");
        setOpaque(false);
        setLayout(new GridLayout(1, 2, 12, 0));
        setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(MultiplayerTheme.SURFACE_LIGHT),
                "Diplomacy", 0, 0, MultiplayerTheme.bodyFont(Font.BOLD, 13),
                MultiplayerTheme.GOLD));
        configureControls();
        add(relationControls());
        add(requestControls());
        updateControls();
    }

    public void render(MatchViewState next) {
        state = Objects.requireNonNull(next, "next");
        rebuildTargets();
        rebuildIncomingRequests();
        updateControls();
    }

    public boolean isDeclareWarEnabled() {
        return declareWar.isEnabled();
    }

    public boolean isRequestAllianceEnabled() {
        return requestAlliance.isEnabled();
    }

    public boolean isBreakAllianceEnabled() {
        return breakAlliance.isEnabled();
    }

    public boolean isAcceptAllianceEnabled() {
        return acceptAlliance.isEnabled();
    }

    public boolean isRejectAllianceEnabled() {
        return rejectAlliance.isEnabled();
    }

    public void selectTarget(String playerId) {
        for (int index = 0; index < target.getItemCount(); index++) {
            if (target.getItemAt(index).id().equals(playerId)) {
                target.setSelectedIndex(index);
                return;
            }
        }
    }

    public void selectIncomingRequest(String requestId) {
        for (int index = 0; index < incoming.getItemCount(); index++) {
            if (incoming.getItemAt(index).id().equals(requestId)) {
                incoming.setSelectedIndex(index);
                return;
            }
        }
    }

    public void clickDeclareWar() {
        declareWar.doClick();
    }

    public void clickRequestAlliance() {
        requestAlliance.doClick();
    }

    public void clickAcceptAlliance() {
        acceptAlliance.doClick();
    }

    private void configureControls() {
        target.setRenderer(new PlayerRenderer());
        target.setPreferredSize(new Dimension(190, 30));
        target.addActionListener(event -> updateControls());
        incoming.setRenderer(new RequestRenderer());
        incoming.setPreferredSize(new Dimension(190, 30));
        incoming.addActionListener(event -> updateControls());
        declareWar.addActionListener(event -> withTarget(player ->
                receiptHandler.accept(actions.declareWar(player.id()))));
        requestAlliance.addActionListener(event -> withTarget(player ->
                receiptHandler.accept(actions.requestAlliance(player.id()))));
        breakAlliance.addActionListener(event -> withTarget(player ->
                receiptHandler.accept(actions.breakAlliance(player.id()))));
        acceptAlliance.addActionListener(event -> withIncoming(request ->
                receiptHandler.accept(actions.acceptAlliance(request.id()))));
        rejectAlliance.addActionListener(event -> withIncoming(request ->
                receiptHandler.accept(actions.rejectAlliance(request.id()))));
    }

    private JPanel relationControls() {
        JPanel panel = new JPanel(new BorderLayout(8, 4));
        panel.setOpaque(false);
        relation.setForeground(MultiplayerTheme.MUTED);
        relation.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 12));
        panel.add(relation, BorderLayout.NORTH);
        panel.add(target, BorderLayout.CENTER);
        JPanel buttons = transparentFlow();
        buttons.add(requestAlliance);
        buttons.add(declareWar);
        buttons.add(breakAlliance);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel requestControls() {
        JPanel panel = new JPanel(new BorderLayout(8, 4));
        panel.setOpaque(false);
        JLabel title = new JLabel("Incoming alliance requests");
        title.setForeground(MultiplayerTheme.MUTED);
        title.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 12));
        panel.add(title, BorderLayout.NORTH);
        panel.add(incoming, BorderLayout.CENTER);
        JPanel buttons = transparentFlow();
        buttons.add(acceptAlliance);
        buttons.add(rejectAlliance);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void rebuildTargets() {
        String selected = selectedTarget() == null ? "" : selectedTarget().id();
        target.removeAllItems();
        state.players().stream().filter(player -> !player.id().equals(state.localPlayerId()))
                .forEach(target::addItem);
        selectTarget(selected);
    }

    private void rebuildIncomingRequests() {
        String selected = selectedIncoming() == null ? "" : selectedIncoming().id();
        incoming.removeAllItems();
        state.allianceRequests().stream().filter(request -> request.incomingFor(state.localPlayerId()))
                .forEach(incoming::addItem);
        selectIncomingRequest(selected);
    }

    private void updateControls() {
        RemotePlayerState player = selectedTarget();
        RemoteAllianceRequest request = selectedIncoming();
        boolean localTurn = state != null && state.localTurn();
        boolean allied = player != null && "ALLIED".equals(player.relation());
        boolean enemy = player != null && "ENEMY".equals(player.relation());
        boolean pending = state != null && player != null && state.allianceRequests().stream()
                .anyMatch(value -> value.between(state.localPlayerId(), player.id()));
        declareWar.setEnabled(localTurn && player != null && !enemy);
        requestAlliance.setEnabled(localTurn && player != null && !allied && !pending);
        breakAlliance.setEnabled(player != null && allied);
        acceptAlliance.setEnabled(localTurn && request != null);
        rejectAlliance.setEnabled(localTurn && request != null);
        declareWar.setToolTipText(localTurn
                ? "Immediately changes the relation to Enemy"
                : "War can only be declared during your turn");
        requestAlliance.setToolTipText(pending
                ? "An alliance request is already pending"
                : "The other player must accept during their turn");
        breakAlliance.setToolTipText("An alliance may be broken at any time");
        String relationName = player == null ? "Select a player" : player.relation();
        relation.setText("Relation: " + relationName + (allied ? "  •  shared vision" : ""));
        relation.setForeground(relationColor(relationName));
    }

    private RemotePlayerState selectedTarget() {
        return target.getSelectedItem() instanceof RemotePlayerState player ? player : null;
    }

    private RemoteAllianceRequest selectedIncoming() {
        return incoming.getSelectedItem() instanceof RemoteAllianceRequest request ? request : null;
    }

    private void withTarget(Consumer<RemotePlayerState> operation) {
        RemotePlayerState player = selectedTarget();
        if (player != null) operation.accept(player);
    }

    private void withIncoming(Consumer<RemoteAllianceRequest> operation) {
        RemoteAllianceRequest request = selectedIncoming();
        if (request != null) operation.accept(request);
    }

    private static JPanel transparentFlow() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        panel.setOpaque(false);
        return panel;
    }

    private static Color relationColor(String status) {
        return switch (status) {
            case "ENEMY" -> MultiplayerTheme.DANGER;
            case "ALLIED" -> MultiplayerTheme.SUCCESS;
            default -> MultiplayerTheme.MUTED;
        };
    }

    private static final class PlayerRenderer extends DefaultListCellRenderer {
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
                label.setText("●  " + player.username() + " — " + player.relation());
                label.setForeground(relationColor(player.relation()));
            }
            return label;
        }
    }

    private static final class RequestRenderer extends DefaultListCellRenderer {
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
            if (value instanceof RemoteAllianceRequest request) {
                label.setText("From " + request.requesterUsername());
                label.setForeground(MultiplayerTheme.SUCCESS);
            }
            return label;
        }
    }
}
