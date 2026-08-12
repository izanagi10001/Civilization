package view.ui;

import view.MainFrame;
import view.assets.AssetManager;
import controller.GameInitializer;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class MainMenuPanel extends JPanel {

    private final BufferedImage background;

    public MainMenuPanel(MainFrame mainFrame) {
        this.background = AssetManager.getAsset("MENU_BG");
        setLayout(new BorderLayout());

        JPanel buttonContainer = new JPanel();
        buttonContainer.setOpaque(false);
        buttonContainer.setLayout(new FlowLayout(FlowLayout.CENTER, 40, 0));
        buttonContainer.setBorder(BorderFactory.createEmptyBorder(0, 0, 70, 0));

        BufferedImage buttonBg = AssetManager.getAsset("BUTTON_BG");

        int btnWidth = 300, btnHeight = 75;

        CustomButton newGameBtn = new CustomButton("NEW GAME", buttonBg, btnWidth, btnHeight);
        newGameBtn.addActionListener(e -> {
            mainFrame.setGameState(new GameInitializer().setupNewGame());
            mainFrame.launchGame();
        });

        if (mainFrame.getSaveManager().hasSave()) {
            CustomButton continueBtn = new CustomButton("CONTINUE", buttonBg, btnWidth, btnHeight);
            continueBtn.addActionListener(e -> {
                var loaded = mainFrame.getSaveManager().load();
                if (loaded.isPresent()) {
                    mainFrame.setGameState(loaded.get());
                    mainFrame.launchGame();
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to load corrupted Save!", "Error", JOptionPane.ERROR_MESSAGE);
                }
            });
            buttonContainer.add(continueBtn);
        }

        buttonContainer.add(newGameBtn);

        CustomButton exitBtn = new CustomButton("EXIT", buttonBg, btnWidth, btnHeight);
        exitBtn.addActionListener(e -> System.exit(0));
        buttonContainer.add(exitBtn);

        add(buttonContainer, BorderLayout.SOUTH);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (background != null) {
            ((Graphics2D)g).setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(background, 0, 0, getWidth(), getHeight(), null);
        } else {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}
