package view.multiplayer;

import client.controller.LobbyEntryMode;
import client.controller.OnlineConnectionIntent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Objects;
import java.util.function.Consumer;

public final class ConnectionPanel extends JPanel {
    private final Consumer<OnlineConnectionIntent> connectionHandler;
    private final JTextField hostField = new JTextField("127.0.0.1", 22);
    private final JTextField portField = new JTextField("5050", 8);
    private final JTextField usernameField = new JTextField(22);
    private final JTextField lobbyIdField = new JTextField(22);
    private final JButton createButton = new JButton("Create Lobby");
    private final JButton joinButton = new JButton("Join Lobby");
    private final JLabel feedbackLabel = new JLabel(" ", SwingConstants.CENTER);

    public ConnectionPanel(Consumer<OnlineConnectionIntent> connectionHandler) {
        this.connectionHandler = Objects.requireNonNull(connectionHandler, "connectionHandler");
        setLayout(new GridBagLayout());
        setBackground(MultiplayerTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(34, 34, 34, 34));
        add(buildCard());
        createButton.addActionListener(event -> submit(LobbyEntryMode.CREATE));
        joinButton.addActionListener(event -> submit(LobbyEntryMode.JOIN));
        lobbyIdField.addActionListener(event -> submit(LobbyEntryMode.JOIN));
    }

    public void setBusy(boolean busy, String message) {
        setControlsEnabled(!busy);
        feedbackLabel.setForeground(MultiplayerTheme.MUTED);
        feedbackLabel.setText(textOrSpace(message));
    }

    public void showError(String message) {
        setControlsEnabled(true);
        feedbackLabel.setForeground(MultiplayerTheme.DANGER);
        feedbackLabel.setText(textOrSpace(message));
    }

    public void clearFeedback() {
        feedbackLabel.setText(" ");
    }

    private JPanel buildCard() {
        JPanel card = MultiplayerTheme.surfacePanel();
        card.setOpaque(false);
        card.setPreferredSize(new Dimension(590, 610));
        card.setBorder(BorderFactory.createEmptyBorder(42, 54, 42, 54));
        card.setLayout(new BorderLayout(0, 28));

        JPanel heading = new JPanel(new BorderLayout(0, 8));
        heading.setOpaque(false);
        JLabel title = new JLabel("ONLINE CIVILIZATION", SwingConstants.CENTER);
        title.setForeground(MultiplayerTheme.GOLD);
        title.setFont(MultiplayerTheme.titleFont(31));
        JLabel subtitle = new JLabel("Connect to a server, then create or join a lobby", SwingConstants.CENTER);
        subtitle.setForeground(MultiplayerTheme.MUTED);
        subtitle.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 14));
        heading.add(title, BorderLayout.NORTH);
        heading.add(subtitle, BorderLayout.CENTER);
        card.add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(6, 0, 4, 0);
        addField(form, constraints, "Server address", hostField);
        addField(form, constraints, "Server port", portField);
        addField(form, constraints, "Username", usernameField);
        addField(form, constraints, "Lobby ID (only when joining)", lobbyIdField);
        card.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridBagLayout());
        actions.setOpaque(false);
        GridBagConstraints actionConstraints = new GridBagConstraints();
        actionConstraints.gridx = 0;
        actionConstraints.gridy = 0;
        actionConstraints.weightx = 1;
        actionConstraints.fill = GridBagConstraints.HORIZONTAL;
        actionConstraints.insets = new Insets(0, 0, 0, 7);
        styleButton(createButton, true);
        actions.add(createButton, actionConstraints);
        actionConstraints.gridx = 1;
        actionConstraints.insets = new Insets(0, 7, 0, 0);
        styleButton(joinButton, false);
        actions.add(joinButton, actionConstraints);
        actionConstraints.gridx = 0;
        actionConstraints.gridy = 1;
        actionConstraints.gridwidth = 2;
        actionConstraints.insets = new Insets(18, 0, 0, 0);
        feedbackLabel.setForeground(MultiplayerTheme.MUTED);
        feedbackLabel.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 13));
        actions.add(feedbackLabel, actionConstraints);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private static void addField(
            JPanel form,
            GridBagConstraints constraints,
            String labelText,
            JTextField field
    ) {
        JLabel label = new JLabel(labelText);
        label.setForeground(MultiplayerTheme.TEXT);
        label.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 14));
        form.add(label, constraints);
        constraints.gridy++;
        MultiplayerTheme.styleField(field);
        form.add(field, constraints);
        constraints.gridy++;
        constraints.insets = new Insets(12, 0, 4, 0);
    }

    private static void styleButton(JButton button, boolean primary) {
        button.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 15));
        button.setForeground(primary ? MultiplayerTheme.BACKGROUND : MultiplayerTheme.TEXT);
        button.setBackground(primary ? MultiplayerTheme.GOLD : MultiplayerTheme.SURFACE_LIGHT);
        button.setFocusPainted(false);
        button.setPreferredSize(new Dimension(210, 48));
    }

    private void submit(LobbyEntryMode mode) {
        try {
            int port = Integer.parseInt(portField.getText().trim());
            OnlineConnectionIntent intent = mode == LobbyEntryMode.CREATE
                    ? OnlineConnectionIntent.create(hostField.getText(), port, usernameField.getText())
                    : OnlineConnectionIntent.join(hostField.getText(), port, usernameField.getText(),
                    lobbyIdField.getText());
            setBusy(true, "Connecting to server...");
            connectionHandler.accept(intent);
        } catch (IllegalArgumentException exception) {
            showError(Objects.requireNonNullElse(exception.getMessage(), "Invalid connection details"));
        }
    }

    private void setControlsEnabled(boolean enabled) {
        hostField.setEnabled(enabled);
        portField.setEnabled(enabled);
        usernameField.setEnabled(enabled);
        lobbyIdField.setEnabled(enabled);
        createButton.setEnabled(enabled);
        joinButton.setEnabled(enabled);
    }

    private static String textOrSpace(String value) {
        String text = Objects.requireNonNullElse(value, "").trim();
        return text.isEmpty() ? " " : text;
    }
}
