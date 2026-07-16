package view.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class SlidingMenuPanel extends JPanel {

    private boolean isOpened = false;
    private final int openX;
    private final int closedX;
    private Timer slideTimer;

    public SlidingMenuPanel(int screenWidth, int screenHeight, int menuWidth) {
        this.openX = screenWidth - menuWidth;
        this.closedX = screenWidth - 30;

        setLayout(new BorderLayout());
        setOpaque(false);
        setBounds(closedX, 100, menuWidth, screenHeight - 200);

        JPanel toggleHandle = new JPanel();
        toggleHandle.setPreferredSize(new Dimension(30, screenHeight - 200));
        toggleHandle.setBackground(new Color(40, 50, 60, 230));
        toggleHandle.setBorder(BorderFactory.createMatteBorder(2, 2, 2, 0, new Color(212, 175, 55, 180)));
        toggleHandle.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JLabel arrowLabel = new JLabel(" < ");
        arrowLabel.setForeground(new Color(245, 220, 130));
        arrowLabel.setFont(new Font("Monospaced", Font.BOLD, 18));
        toggleHandle.add(arrowLabel);

        JPanel contentPanel = new JPanel();
        contentPanel.setBackground(new Color(25, 30, 40, 230));
        contentPanel.setBorder(BorderFactory.createMatteBorder(2, 0, 2, 2, new Color(212, 175, 55, 180)));

        JLabel title = new JLabel("Production Menu");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Serif", Font.BOLD, 22));
        contentPanel.add(title);

        toggleHandle.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                isOpened = !isOpened;
                arrowLabel.setText(isOpened ? " > " : " < ");
                animateSlide();
            }
        });

        add(toggleHandle, BorderLayout.WEST);
        add(contentPanel, BorderLayout.CENTER);
    }

    private void animateSlide() {
        if (slideTimer != null && slideTimer.isRunning()) slideTimer.stop();

        int targetX = isOpened ? openX : closedX;
        slideTimer = new Timer(15, e -> {
            int currentX = getX();
            if (Math.abs(currentX - targetX) <= 15) {
                setLocation(targetX, getY());
                slideTimer.stop();
            } else {
                int direction = (targetX > currentX) ? 1 : -1;
                setLocation(currentX + (direction * 15), getY());
            }
            getParent().repaint();
        });
        slideTimer.start();
    }
}