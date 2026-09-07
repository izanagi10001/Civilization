package view.multiplayer;

import client.controller.LobbyUiActions;
import client.controller.ChatUiActions;
import client.chat.ChatMessageView;
import client.network.SendStatus;
import protocol.message.MessageId;
import client.lobby.LobbyPlayerState;
import client.lobby.LobbyViewState;
import client.lobby.LobbyViewStatus;
import client.network.SendReceipt;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Objects;

public final class LobbyPanel extends JPanel {
    private static final String MAP_PLACEHOLDER = "Select a map";
    private final LobbyUiActions actions;
    private final ChatPanel chatPanel;
    private final JLabel lobbyIdLabel = new JLabel();
    private final JLabel capacityLabel = new JLabel();
    private final JLabel statusLabel = new JLabel("Waiting for server state", SwingConstants.CENTER);
    private final DefaultListModel<LobbyPlayerState> players = new DefaultListModel<>();
    private final JList<LobbyPlayerState> playerList = new JList<>(players);
    private final JComboBox<String> mapSelector = new JComboBox<>();
    private final JButton readyButton = new JButton("Ready");
    private final JButton startButton = new JButton("Start Game");
    private final JButton leaveButton = new JButton("Leave Lobby");
    private LobbyViewState state;
    private boolean rendering;

    public LobbyPanel(LobbyUiActions actions) {
        this(actions, text -> new SendReceipt(MessageId.create(), SendStatus.CLOSED, 0,
                "Chat is unavailable"));
    }

    public LobbyPanel(LobbyUiActions actions, ChatUiActions chatActions) {
        this.actions = Objects.requireNonNull(actions, "actions");
        chatPanel = new ChatPanel(chatActions);
        setLayout(new BorderLayout(24, 24));
        setBackground(MultiplayerTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(30, 38, 30, 38));
        add(buildHeader(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
        add(chatPanel, BorderLayout.EAST);
        add(buildActions(), BorderLayout.SOUTH);
        configureEvents();
    }

    public void renderChat(List<ChatMessageView> history) {
        chatPanel.render(history);
    }

    public void render(LobbyViewState nextState) {
        state = Objects.requireNonNull(nextState, "nextState");
        rendering = true;
        lobbyIdLabel.setText("Lobby  " + state.lobbyId());
        capacityLabel.setText(state.players().size() + " / " + state.maximumPlayers() + " players");
        players.clear();
        state.players().forEach(players::addElement);
        rebuildMaps(state.availableMapIds(), state.selectedMapId().orElse(""));
        boolean waiting = state.status() == LobbyViewStatus.WAITING;
        mapSelector.setEnabled(waiting && state.isLocalHost() && mapSelector.getItemCount() > 1);
        readyButton.setEnabled(waiting && state.localPlayer().isPresent());
        readyButton.setText(state.isLocalReady() ? "Not Ready" : "Ready");
        readyButton.setBackground(state.isLocalReady() ? MultiplayerTheme.DANGER : MultiplayerTheme.SUCCESS);
        startButton.setVisible(state.isLocalHost());
        startButton.setEnabled(state.canStart());
        statusLabel.setForeground(state.canStart() ? MultiplayerTheme.SUCCESS : MultiplayerTheme.MUTED);
        statusLabel.setText(statusText(state));
        rendering = false;
        revalidate();
        repaint();
    }

    public void showServerMessage(String message, boolean error) {
        statusLabel.setForeground(error ? MultiplayerTheme.DANGER : MultiplayerTheme.MUTED);
        statusLabel.setText(Objects.requireNonNullElse(message, ""));
    }

    public int displayedPlayerCount() {
        return players.size();
    }

    public boolean isStartActionVisible() {
        return startButton.isVisible();
    }

    public boolean isStartActionEnabled() {
        return startButton.isEnabled();
    }

    public boolean isMapSelectionEnabled() {
        return mapSelector.isEnabled();
    }

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 6));
        header.setOpaque(false);
        JLabel title = new JLabel("MULTIPLAYER LOBBY");
        title.setForeground(MultiplayerTheme.GOLD);
        title.setFont(MultiplayerTheme.titleFont(30));
        lobbyIdLabel.setForeground(MultiplayerTheme.MUTED);
        lobbyIdLabel.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 13));
        capacityLabel.setForeground(MultiplayerTheme.TEXT);
        capacityLabel.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 14));
        header.add(title, BorderLayout.NORTH);
        header.add(lobbyIdLabel, BorderLayout.CENTER);
        header.add(capacityLabel, BorderLayout.EAST);
        return header;
    }

    private JComponent buildContent() {
        JPanel content = new JPanel(new GridBagLayout());
        content.setOpaque(false);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = 0;
        constraints.fill = GridBagConstraints.BOTH;
        constraints.weighty = 1;
        constraints.gridx = 0;
        constraints.weightx = 0.62;
        constraints.insets = new Insets(0, 0, 0, 12);
        content.add(buildPlayersCard(), constraints);
        constraints.gridx = 1;
        constraints.weightx = 0.38;
        constraints.insets = new Insets(0, 12, 0, 0);
        content.add(buildSettingsCard(), constraints);
        return content;
    }

    private JComponent buildPlayersCard() {
        JPanel card = MultiplayerTheme.surfacePanel();
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        card.setLayout(new BorderLayout(0, 16));
        JLabel title = new JLabel("Players");
        title.setForeground(MultiplayerTheme.TEXT);
        title.setFont(MultiplayerTheme.titleFont(21));
        card.add(title, BorderLayout.NORTH);
        playerList.setOpaque(false);
        playerList.setBackground(MultiplayerTheme.SURFACE);
        playerList.setForeground(MultiplayerTheme.TEXT);
        playerList.setFixedCellHeight(58);
        playerList.setCellRenderer(new PlayerCellRenderer());
        JScrollPane scroll = new JScrollPane(playerList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(MultiplayerTheme.SURFACE);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildSettingsCard() {
        JPanel card = MultiplayerTheme.surfacePanel();
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(26, 26, 26, 26));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        JLabel mapTitle = new JLabel("Battle Map");
        mapTitle.setForeground(MultiplayerTheme.TEXT);
        mapTitle.setFont(MultiplayerTheme.titleFont(21));
        mapTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel hint = new JLabel("Only the Host can change the map");
        hint.setForeground(MultiplayerTheme.MUTED);
        hint.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 12));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        mapSelector.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
        mapSelector.setAlignmentX(Component.LEFT_ALIGNMENT);
        mapSelector.setRenderer(new MapCellRenderer());
        MultiplayerTheme.styleField(mapSelector);
        card.add(mapTitle);
        card.add(Box.createVerticalStrut(5));
        card.add(hint);
        card.add(Box.createVerticalStrut(18));
        card.add(mapSelector);
        card.add(Box.createVerticalGlue());
        JLabel ruleTitle = new JLabel("Start conditions");
        ruleTitle.setForeground(MultiplayerTheme.TEXT);
        ruleTitle.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 15));
        ruleTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel rules = new JLabel("<html>Select a map<br>Reach minimum player count<br>Every player must be Ready</html>");
        rules.setForeground(MultiplayerTheme.MUTED);
        rules.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 13));
        rules.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(ruleTitle);
        card.add(Box.createVerticalStrut(8));
        card.add(rules);
        return card;
    }

    private JComponent buildActions() {
        JPanel root = new JPanel(new BorderLayout(16, 10));
        root.setOpaque(false);
        statusLabel.setForeground(MultiplayerTheme.MUTED);
        statusLabel.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 13));
        root.add(statusLabel, BorderLayout.NORTH);
        JPanel actionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        actionsPanel.setOpaque(false);
        styleAction(leaveButton, MultiplayerTheme.SURFACE_LIGHT, MultiplayerTheme.TEXT);
        styleAction(readyButton, MultiplayerTheme.SUCCESS, MultiplayerTheme.BACKGROUND);
        styleAction(startButton, MultiplayerTheme.GOLD, MultiplayerTheme.BACKGROUND);
        actionsPanel.add(leaveButton);
        actionsPanel.add(readyButton);
        actionsPanel.add(startButton);
        root.add(actionsPanel, BorderLayout.CENTER);
        return root;
    }

    private void configureEvents() {
        leaveButton.addActionListener(event -> {
            if (state != null) showReceipt(actions.leave(state.lobbyId()));
        });
        readyButton.addActionListener(event -> {
            if (state != null) showReceipt(actions.setReady(state.lobbyId(), !state.isLocalReady()));
        });
        startButton.addActionListener(event -> {
            if (state != null && state.canStart()) showReceipt(actions.start(state.lobbyId()));
        });
        mapSelector.addActionListener(event -> {
            if (rendering || state == null || !state.isLocalHost()) return;
            Object selected = mapSelector.getSelectedItem();
            if (selected instanceof String mapId && !MAP_PLACEHOLDER.equals(mapId)) {
                showReceipt(actions.selectMap(state.lobbyId(), mapId));
            }
        });
    }

    private void rebuildMaps(List<String> maps, String selectedMap) {
        mapSelector.removeAllItems();
        mapSelector.addItem(MAP_PLACEHOLDER);
        maps.forEach(mapSelector::addItem);
        mapSelector.setSelectedItem(selectedMap.isEmpty() ? MAP_PLACEHOLDER : selectedMap);
    }

    private void showReceipt(SendReceipt receipt) {
        if (receipt.accepted()) {
            showServerMessage("Request sent. Waiting for the authoritative server response...", false);
        } else {
            showServerMessage(receipt.detail(), true);
        }
    }

    private static String statusText(LobbyViewState state) {
        if (state.status() == LobbyViewStatus.STARTED) return "Match accepted by server. Loading game state...";
        if (!state.isLocalHost()) return "Waiting for the Host to start the match";
        if (state.selectedMapId().isEmpty()) return "Select a map before starting";
        if (state.players().size() < state.minimumPlayers()) {
            return "At least " + state.minimumPlayers() + " players are required";
        }
        if (!state.allPlayersReady()) return "Every player must be Ready";
        return "All conditions satisfied. The match can start";
    }

    private static void styleAction(JButton button, Color background, Color foreground) {
        button.setPreferredSize(new Dimension(150, 44));
        button.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 14));
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFocusPainted(false);
    }

    private static final class PlayerCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean focused
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
            LobbyPlayerState player = (LobbyPlayerState) value;
            String host = player.host() ? "  HOST" : "";
            String ready = player.ready() ? "READY" : "NOT READY";
            label.setText(player.username() + host + "                                  " + ready);
            label.setForeground(player.ready() ? MultiplayerTheme.SUCCESS : MultiplayerTheme.TEXT);
            label.setBackground(selected ? MultiplayerTheme.SURFACE_LIGHT : MultiplayerTheme.SURFACE);
            label.setFont(MultiplayerTheme.bodyFont(player.host() ? Font.BOLD : Font.PLAIN, 15));
            label.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(60, 76, 94)));
            return label;
        }
    }

    private static final class MapCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean selected,
                boolean focused
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof String mapId) label.setText(displayMapName(mapId));
            return label;
        }

        private static String displayMapName(String mapId) {
            return switch (mapId) {
                case "BALANCED_PANGAEA" -> "Balanced Pangaea";
                case "TWIN_CONTINENTS" -> "Twin Continents";
                case "ISLAND_CHAINS" -> "Island Chains";
                default -> mapId;
            };
        }
    }
}
