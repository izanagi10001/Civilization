package view.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

public class CustomButton extends JButton {

    private final BufferedImage normalImage;
    private float scale = 1.0f;
    private Timer animTimer;

    public CustomButton(String text, BufferedImage image, int targetWidth, int targetHeight) {
        super(text);
        this.normalImage = image;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(new Cursor(Cursor.HAND_CURSOR));

        Dimension size = new Dimension(targetWidth, targetHeight);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (isEnabled()) animateToScale(1.08f);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                if (isEnabled()) animateToScale(1.0f);
            }
            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) animateToScale(0.95f);
            }
            @Override
            public void mouseReleased(MouseEvent e) {
                if (!isEnabled()) return;
                if (contains(e.getPoint())) { animateToScale(1.08f); }
                else { animateToScale(1.0f); }
            }
        });
    }

    private void animateToScale(float targetScale) {
        if (animTimer != null && animTimer.isRunning()) {
            animTimer.stop();
        }

        animTimer = new Timer(15, e -> {
            if (Math.abs(scale - targetScale) < 0.02f) {
                scale = targetScale;
                animTimer.stop();
            } else {
                scale += (targetScale - scale) * 0.2f;
            }
            repaint();
        });
        animTimer.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2d = (Graphics2D) g.create();
        if (!isEnabled()) {
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
        }
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        double centerX = getWidth() / 2.0;
        double centerY = getHeight() / 2.0;

        AffineTransform transform = g2d.getTransform();
        transform.translate(centerX, centerY);
        transform.scale(scale, scale);
        transform.translate(-centerX, -centerY);
        g2d.setTransform(transform);

        if (normalImage != null) {
            g2d.drawImage(normalImage, 0, 0, getWidth(), getHeight(), null);
        } else {
            g2d.setColor(new Color(65, 75, 90));
            g2d.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 14, 14);
        }

        String text = getText();
        if (text != null && !text.isEmpty()) {
            int fontSize = (int) (getHeight() * 0.35);
            Font font = new Font("Serif", Font.BOLD, fontSize);
            g2d.setFont(font);
            FontMetrics fm = g2d.getFontMetrics();
            while (fontSize > 10 && fm.stringWidth(text) > getWidth() - 20) {
                fontSize--;
                font = font.deriveFont((float) fontSize);
                g2d.setFont(font);
                fm = g2d.getFontMetrics();
            }

            int textX = (getWidth() - fm.stringWidth(text)) / 2;
            int textY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();

            g2d.setColor(new Color(20, 20, 20, 180));
            g2d.drawString(text, textX + 3, textY + 3);

            g2d.setColor(new Color(245, 220, 130));
            g2d.drawString(text, textX, textY);
        }
        g2d.dispose();
    }

    @Override
    public void removeNotify() {
        if (animTimer != null) animTimer.stop();
        super.removeNotify();
    }
}
