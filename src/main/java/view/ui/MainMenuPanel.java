package view.ui;

import view.MainFrame;
import view.assets.AssetManager;
import view.scenario.EvaluationScenarioDialog;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class MainMenuPanel extends JPanel {

    private final BufferedImage background;

    public MainMenuPanel(MainFrame mainFrame) {
        this.background = AssetManager.getAsset("MENU_BG");
        setLayout(new BorderLayout());

        JPanel buttonContainer = new JPanel(new GridBagLayout());
        buttonContainer.setOpaque(false);
        buttonContainer.setBorder(BorderFactory.createEmptyBorder(0, 0, 55, 0));
        JPanel buttonGrid = new JPanel(new GridBagLayout());
        buttonGrid.setOpaque(false);

        BufferedImage buttonBg = AssetManager.getAsset("BUTTON_BG");

        int btnWidth = 290, btnHeight = 68;

        CustomButton newGameBtn = new CustomButton("NEW GAME", buttonBg, btnWidth, btnHeight);
        newGameBtn.setToolTipText("Start a new game with a fresh random seed.");
        newGameBtn.addActionListener(e -> mainFrame.startNewGame());

        CustomButton loadGameBtn = new CustomButton("LOAD GAME", buttonBg, btnWidth, btnHeight);
        loadGameBtn.setToolTipText("Load a manual save slot or Autosave.");
        loadGameBtn.addActionListener(e -> mainFrame.loadGameFromMenu(this));

        CustomButton scenariosBtn = new CustomButton("EVALUATION", buttonBg, btnWidth, btnHeight);
        scenariosBtn.setToolTipText("Launch a small deterministic scenario for project presentation.");
        scenariosBtn.addActionListener(e -> EvaluationScenarioDialog.choose(this)
                .ifPresent(mainFrame::launchEvaluationScenario));

        CustomButton mapEditorBtn = new CustomButton("MAP EDITOR", buttonBg, btnWidth, btnHeight);
        mapEditorBtn.setToolTipText("Create, save, load and play a custom hex map.");
        mapEditorBtn.addActionListener(e -> mainFrame.openMapEditor());

        CustomButton settingsBtn = new CustomButton("SETTINGS", buttonBg, btnWidth, btnHeight);
        settingsBtn.setToolTipText("Adjust background music volume and mute state.");
        settingsBtn.addActionListener(e -> mainFrame.showSettings(this));

        CustomButton onlineBtn = new CustomButton("ONLINE MULTIPLAYER", buttonBg, btnWidth, btnHeight);
        onlineBtn.setToolTipText("Connect to a multiplayer server and enter a lobby.");
        onlineBtn.addActionListener(e -> mainFrame.openOnlineMultiplayer());

        CustomButton exitBtn = new CustomButton("EXIT", buttonBg, btnWidth, btnHeight);
        exitBtn.setToolTipText("Close the game.");
        exitBtn.addActionListener(e -> mainFrame.exitApplication());

        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(8, 12, 8, 12);
        constraints.gridx = 0;
        constraints.gridy = 0;
        buttonGrid.add(newGameBtn, constraints);
        constraints.gridx = 1;
        buttonGrid.add(loadGameBtn, constraints);
        constraints.gridx = 0;
        constraints.gridy = 1;
        buttonGrid.add(scenariosBtn, constraints);
        constraints.gridx = 1;
        buttonGrid.add(mapEditorBtn, constraints);
        constraints.gridx = 0;
        constraints.gridy = 2;
        buttonGrid.add(settingsBtn, constraints);
        constraints.gridx = 1;
        buttonGrid.add(onlineBtn, constraints);
        constraints.gridx = 0;
        constraints.gridy = 3;
        constraints.gridwidth = 2;
        buttonGrid.add(exitBtn, constraints);
        buttonContainer.add(buttonGrid);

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
