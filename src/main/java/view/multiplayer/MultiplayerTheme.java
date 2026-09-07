package view.multiplayer;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

final class MultiplayerTheme {
    static final Color BACKGROUND = new Color(15, 23, 35);
    static final Color SURFACE = new Color(28, 40, 56);
    static final Color SURFACE_LIGHT = new Color(39, 55, 74);
    static final Color GOLD = new Color(222, 184, 88);
    static final Color TEXT = new Color(239, 235, 220);
    static final Color MUTED = new Color(157, 171, 185);
    static final Color SUCCESS = new Color(91, 194, 133);
    static final Color DANGER = new Color(222, 103, 93);

    private MultiplayerTheme() {
    }

    static Font titleFont(float size) {
        return new Font("Serif", Font.BOLD, Math.round(size));
    }

    static Font bodyFont(int style, float size) {
        return new Font("SansSerif", style, Math.round(size));
    }

    static JPanel surfacePanel() {
        return new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(SURFACE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
                g2.dispose();
            }
        };
    }

    static void styleField(JComponent component) {
        component.setFont(bodyFont(Font.PLAIN, 15));
        component.setForeground(TEXT);
        component.setBackground(SURFACE_LIGHT);
        component.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(79, 99, 119)),
                BorderFactory.createEmptyBorder(9, 11, 9, 11)));
    }
}
