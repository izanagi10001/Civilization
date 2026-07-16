package view.ui;

import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class MainMenuPanel extends JPanel {

    private final BufferedImage background;
    private final Runnable onStartGame;

    public MainMenuPanel(Runnable onStartGame) {
        this.onStartGame = onStartGame;
        this.background = AssetManager.getAsset("MENU_BG");

        setLayout(new BorderLayout());

        JPanel buttonContainer = new JPanel();
        buttonContainer.setOpaque(false);
        buttonContainer.setLayout(new FlowLayout(FlowLayout.CENTER, 40, 0));
        buttonContainer.setBorder(BorderFactory.createEmptyBorder(0, 0, 70, 0));

        BufferedImage buttonBg = AssetManager.getAsset("BUTTON_BG");

        int btnWidth = 300;
        int btnHeight = 75;

        CustomButton startBtn = new CustomButton("START GAME", buttonBg, btnWidth, btnHeight);
        CustomButton settingsBtn = new CustomButton("SETTINGS", buttonBg, btnWidth, btnHeight);
        CustomButton exitBtn = new CustomButton("EXIT", buttonBg, btnWidth, btnHeight);

        startBtn.addActionListener(e -> {
            if (this.onStartGame != null) {
                this.onStartGame.run();
            }
        });

        settingsBtn.addActionListener(e -> {
            JOptionPane.showMessageDialog(this, "Settings functionality coming soon!", "Settings", JOptionPane.INFORMATION_MESSAGE);
        });

        exitBtn.addActionListener(e -> System.exit(0));

        buttonContainer.add(startBtn);
        buttonContainer.add(settingsBtn);
        buttonContainer.add(exitBtn);

        add(buttonContainer, BorderLayout.SOUTH);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (background != null) {
            Graphics2D g2d = (Graphics2D) g;
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(background, 0, 0, getWidth(), getHeight(), null);
        } else {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}