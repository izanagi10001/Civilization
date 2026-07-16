package view.ui;

import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

public class SlidingMenuPanel extends JPanel {

    private boolean isOpened = false;
    private final int openX;
    private final int closedX;
    private Timer slideTimer;

    public SlidingMenuPanel(int screenWidth, int screenHeight, int menuWidth) {
        this.openX = screenWidth - menuWidth;
        this.closedX = screenWidth - 35;

        setLayout(new BorderLayout());
        setOpaque(false);
        setBounds(closedX, 85, menuWidth, screenHeight - 160);

        JPanel toggleHandle = new JPanel(new GridBagLayout());
        toggleHandle.setPreferredSize(new Dimension(35, screenHeight - 160));
        toggleHandle.setOpaque(false);
        toggleHandle.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JLabel arrowLabel = new JLabel(" < ");
        arrowLabel.setForeground(new Color(245, 220, 130));
        arrowLabel.setFont(new Font("Monospaced", Font.BOLD, 22));
        toggleHandle.add(arrowLabel);

        BufferedImage panelBg = AssetManager.getAsset("PANEL_BG");

        JPanel contentPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (panelBg != null) {
                    Graphics2D g2d = (Graphics2D) g.create();
                    g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g2d.drawImage(panelBg, 0, 0, getWidth(), getHeight(), null);
                    g2d.dispose();
                } else {
                    g.setColor(new Color(25, 30, 40, 230));
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
            }
        };
        contentPanel.setOpaque(false);
        contentPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 10, 20));

        JLabel title = new JLabel("Production Menu");
        title.setForeground(new Color(240, 240, 220));
        title.setFont(new Font("Serif", Font.BOLD, 26));
        contentPanel.add(title);

        toggleHandle.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                isOpened = !isOpened;
                arrowLabel.setText(isOpened ? " > " : " < ");
                animateSlide();
            }
            @Override
            public void mouseEntered(MouseEvent e) {
                toggleHandle.setBackground(new Color(0,0,0, 60));
                toggleHandle.setOpaque(true);
                toggleHandle.repaint();
            }
            @Override
            public void mouseExited(MouseEvent e) {
                toggleHandle.setOpaque(false);
                toggleHandle.repaint();
            }
        });

        JPanel toggleWrapper = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(new Color(15, 20, 30, 150));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(new Color(212, 175, 55, 120));
                g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            }
        };
        toggleWrapper.setOpaque(false);
        toggleWrapper.add(toggleHandle, BorderLayout.CENTER);

        add(toggleWrapper, BorderLayout.WEST);
        add(contentPanel, BorderLayout.CENTER);
    }

    private void animateSlide() {
        if (slideTimer != null && slideTimer.isRunning()) slideTimer.stop();

        int targetX = isOpened ? openX : closedX;
        slideTimer = new Timer(15, e -> {
            int currentX = getX();
            if (Math.abs(currentX - targetX) <= 25) {
                setLocation(targetX, getY());
                slideTimer.stop();
            } else {
                int direction = (targetX > currentX) ? 1 : -1;
                setLocation(currentX + (direction * 35), getY());
            }
            getParent().repaint();
        });
        slideTimer.start();
    }
}