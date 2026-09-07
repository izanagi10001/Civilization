package view.event;

import model.notification.GameNotification;
import model.notification.NotificationType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.Comparator;
import java.util.List;

public final class NotificationHistoryDialog {
    private NotificationHistoryDialog() {
    }

    public static void open(Component parent, String title, List<GameNotification> notifications) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), title,
                JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        JLabel heading = new JLabel(title);
        heading.setFont(new Font("Serif", Font.BOLD, 23));
        root.add(heading, BorderLayout.NORTH);

        JPanel entries = new JPanel();
        entries.setLayout(new BoxLayout(entries, BoxLayout.Y_AXIS));
        List<GameNotification> ordered = notifications.stream()
                .sorted(Comparator.comparingInt(GameNotification::turn).reversed())
                .toList();
        if (ordered.isEmpty()) {
            JLabel empty = new JLabel("No events have been recorded yet.");
            empty.setAlignmentX(Component.CENTER_ALIGNMENT);
            entries.add(Box.createVerticalStrut(30));
            entries.add(empty);
        } else {
            for (GameNotification notification : ordered) {
                entries.add(eventCard(notification));
                entries.add(Box.createVerticalStrut(8));
            }
        }
        JScrollPane scrollPane = new JScrollPane(entries);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(115, 125, 140)));
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scrollPane, BorderLayout.CENTER);

        JButton close = new JButton("Close");
        close.addActionListener(event -> dialog.dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(close);
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setSize(new Dimension(650, 520));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    static JPanel eventCard(GameNotification notification) {
        JPanel card = new JPanel(new BorderLayout(12, 4));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 5, 0, 0, typeColor(notification.type())),
                BorderFactory.createEmptyBorder(9, 12, 9, 12)));
        JLabel type = new JLabel(displayName(notification.type()));
        type.setFont(type.getFont().deriveFont(Font.BOLD, 13f));
        type.setForeground(typeColor(notification.type()));
        JLabel turn = new JLabel("Turn " + notification.turn());
        turn.setForeground(new Color(95, 105, 120));
        JPanel heading = new JPanel(new BorderLayout());
        heading.add(type, BorderLayout.WEST);
        heading.add(turn, BorderLayout.EAST);
        card.add(heading, BorderLayout.NORTH);
        JTextArea details = new JTextArea(notification.message());
        details.setEditable(false);
        details.setFocusable(false);
        details.setOpaque(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setSize(540, Short.MAX_VALUE);
        Dimension preferred = details.getPreferredSize();
        details.setPreferredSize(new Dimension(540, preferred.height));
        card.add(details, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(88, preferred.height + 46)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }

    private static String displayName(NotificationType type) {
        String[] words = type.name().toLowerCase().split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static Color typeColor(NotificationType type) {
        return switch (type) {
            case EVALUATION_SCENARIO -> new Color(115, 80, 190);
            case NATURAL_DISASTER, WILDLIFE_COMBAT, TRIBE_ATTACK, WAR_DECLARED, MISSION_FAILED, SAVE_FAILED, RESOURCE_CRISIS ->
                    new Color(190, 65, 60);
            case ALLIANCE_FORMED, MISSION_COMPLETED, TRADE_COMPLETED, INFRASTRUCTURE_BUILT ->
                    new Color(45, 140, 85);
            case SEASON_CHANGED, HAPPINESS_CHANGED, MISSION_READY, MISSION_AVAILABLE ->
                    new Color(45, 115, 180);
            default -> new Color(145, 105, 45);
        };
    }
}
