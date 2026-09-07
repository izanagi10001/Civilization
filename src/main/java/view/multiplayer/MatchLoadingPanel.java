package view.multiplayer;

import client.lobby.LobbyViewState;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.Objects;

public final class MatchLoadingPanel extends JPanel {
    private final JLabel detail = new JLabel("", SwingConstants.CENTER);

    public MatchLoadingPanel() {
        setLayout(new GridBagLayout());
        setBackground(MultiplayerTheme.BACKGROUND);
        JPanel card = MultiplayerTheme.surfacePanel();
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(48, 70, 48, 70));
        card.setLayout(new BorderLayout(0, 16));
        JLabel title = new JLabel("PREPARING MATCH", SwingConstants.CENTER);
        title.setForeground(MultiplayerTheme.GOLD);
        title.setFont(MultiplayerTheme.titleFont(30));
        detail.setForeground(MultiplayerTheme.MUTED);
        detail.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 15));
        card.add(title, BorderLayout.NORTH);
        card.add(detail, BorderLayout.CENTER);
        add(card);
    }

    public void render(LobbyViewState state) {
        LobbyViewState lobby = Objects.requireNonNull(state, "state");
        detail.setText("Server accepted " + lobby.selectedMapId().orElse("the selected map")
                + ". Waiting for your filtered initial game state...");
    }
}
