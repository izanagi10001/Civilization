package view.multiplayer;

import client.combat.BattleReportView;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.ArrayDeque;
import java.util.Objects;

public final class BattleReportPanel extends JPanel {
    private static final int MAX_REPORTS = 12;
    private final JLabel title = new JLabel("BATTLE REPORTS");
    private final JTextArea details = new JTextArea();
    private final ArrayDeque<BattleReportView> reports = new ArrayDeque<>();

    public BattleReportPanel() {
        setLayout(new BorderLayout(8, 4));
        setBackground(MultiplayerTheme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(MultiplayerTheme.DANGER),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        title.setForeground(MultiplayerTheme.DANGER);
        title.setFont(MultiplayerTheme.bodyFont(Font.BOLD, 13));
        details.setEditable(false);
        details.setOpaque(false);
        details.setForeground(MultiplayerTheme.TEXT);
        details.setFont(MultiplayerTheme.bodyFont(Font.PLAIN, 12));
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        add(title, BorderLayout.NORTH);
        add(details, BorderLayout.CENTER);
        setVisible(false);
    }

    public void render(BattleReportView report) {
        BattleReportView value = Objects.requireNonNull(report, "report");
        reports.addLast(value);
        while (reports.size() > MAX_REPORTS) reports.removeFirst();
        title.setText("BATTLE REPORTS — THROUGH ROUND " + value.round());
        details.setText(String.join("\n\n", reports.stream()
                .map(BattleReportPanel::format).toList()));
        setVisible(true);
        revalidate();
        repaint();
    }

    private static String format(BattleReportView value) {
        String rolls = value.attackerRolls().isEmpty() ? ""
                : "\nAttacker dice: " + String.join(", ", value.attackerRolls())
                + "\nDefender dice: " + String.join(", ", value.defenderRolls())
                + "\nComparisons: " + String.join(", ", value.comparisons());
        String losses = value.defeatedUnitIds().isEmpty() ? ""
                : "\nDefeated units: " + String.join(", ", value.defeatedUnitIds());
        return "Round " + value.round() + " — " + value.attackerUsername()
                + " vs " + value.defenderUsername() + "\n" + value.summary() + rolls + losses;
    }

    public String displayedText() {
        return details.getText();
    }
}
