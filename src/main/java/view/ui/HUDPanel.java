package view.ui;

import controller.TurnController;
import controller.turn.TurnPhaseExecutionException;
import model.game.GameState;
import model.resources.ResourceType;
import view.MainFrame;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class HUDPanel extends JPanel {

    private final GameState gameState;
    private final TurnController turnController;
    private final MainFrame mainFrame;
    private final JLabel foodLabel, woodLabel, stoneLabel, ironLabel, turnLabel, unitLabel;
    private final JLabel happinessLabel, seasonLabel;
    private final BufferedImage background;
    private final Runnable onTurnEnded;
    private final Runnable onTribesRequested;

    public HUDPanel(GameState gameState, TurnController turnController, MainFrame mainFrame,
                    Runnable onTurnEnded, Runnable onTribesRequested) {
        this.gameState = gameState;
        this.turnController = turnController;
        this.mainFrame = mainFrame;
        this.onTurnEnded = onTurnEnded;
        this.onTribesRequested = onTribesRequested;
        this.background = AssetManager.getAsset("HUD_BG");

        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(22, 35, 18, 30));

        JPanel statsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 25, 10));
        statsPanel.setOpaque(false);

        turnLabel = createTextLabel("Turn: 1");
        unitLabel = createTextLabel("Units: 0/0");
        happinessLabel = createTextLabel("Happiness: 0");
        seasonLabel = createTextLabel("Spring");
        foodLabel = createTextLabel("0");
        woodLabel = createTextLabel("0");
        stoneLabel = createTextLabel("0");
        ironLabel = createTextLabel("0");

        statsPanel.add(turnLabel);
        statsPanel.add(Box.createRigidArea(new Dimension(10, 0)));
        statsPanel.add(unitLabel);
        statsPanel.add(happinessLabel);
        statsPanel.add(seasonLabel);
        statsPanel.add(Box.createRigidArea(new Dimension(50, 0)));
        statsPanel.add(createResourceComponent("ICON_FOOD", foodLabel));
        statsPanel.add(createResourceComponent("ICON_WOOD", woodLabel));
        statsPanel.add(createResourceComponent("ICON_STONE", stoneLabel));
        statsPanel.add(createResourceComponent("ICON_IRON", ironLabel));
        add(statsPanel, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 5));
        btnPanel.setOpaque(false);

        CustomButton systemBtn = new CustomButton("MENU", AssetManager.getAsset("BUTTON_BG"), 120, 50);
        systemBtn.addActionListener(e -> showSystemMenu());

        CustomButton tribesBtn = new CustomButton("TRIBES", AssetManager.getAsset("BUTTON_BG"), 120, 50);
        tribesBtn.addActionListener(e -> this.onTribesRequested.run());

        CustomButton endTurnBtn = new CustomButton("", AssetManager.getAsset("BUTTON_END_TURN"), 210, 65);
        endTurnBtn.addActionListener(e -> {
            try {
                turnController.endTurn();
                refreshHUD();
                this.onTurnEnded.run();
            } catch (TurnPhaseExecutionException failure) {
                JOptionPane.showMessageDialog(
                        this,
                        failure.getMessage(),
                        "Turn processing failed",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });

        btnPanel.add(tribesBtn);
        btnPanel.add(systemBtn);
        btnPanel.add(endTurnBtn);
        add(btnPanel, BorderLayout.EAST);

        refreshHUD();
    }

    private void showSystemMenu() {
        String[] options = {"Save Game", "Restart Game", "Main Menu", "Exit to Desktop", "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, "System Menu:", "Pause",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);

        if (choice == 0) {
            boolean success = mainFrame.getSaveManager().save(gameState);
            JOptionPane.showMessageDialog(this, success ? "Game Saved successfully!" : "Failed to Save!", "Save", JOptionPane.INFORMATION_MESSAGE);
        } else if (choice == 1) {
            mainFrame.restartGame();
        } else if (choice == 2) {
            mainFrame.startMenu();
        } else if (choice == 3) {
            System.exit(0);
        }
    }

    private JLabel createTextLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(new Color(245, 235, 200));
        label.setFont(new Font("Serif", Font.BOLD, 20));
        return label;
    }

    private JPanel createResourceComponent(String assetKey, JLabel textLabel) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        panel.setOpaque(false);
        BufferedImage iconImg = AssetManager.getAsset(assetKey);
        if (iconImg != null) {
            panel.add(new JLabel(new ImageIcon(iconImg.getScaledInstance(40, 40, Image.SCALE_SMOOTH))));
        }
        panel.add(textLabel);
        return panel;
    }

    public void refreshHUD() {
        turnLabel.setText("Turn: " + gameState.getCurrentTurn());
        int currentMilitaryUnits = gameState.getPlayerMilitaryUnits().size();
        int militaryCap = gameState.getPlayerTownHall().getMilitaryUnitCap();
        unitLabel.setText("Military: " + currentMilitaryUnits + " / " + militaryCap);
        happinessLabel.setText("Happiness: " + gameState.getHappiness().getScore()
                + " (" + gameState.getHappiness().getStatus().getDisplayName() + ")");
        seasonLabel.setText("Season: " + gameState.getClimateState().getSeason().getDisplayName());
        var treasury = gameState.getPlayerTownHall().getTreasury();
        foodLabel.setText(String.valueOf(treasury.getInventory(ResourceType.FOOD).getAmount()));
        woodLabel.setText(String.valueOf(treasury.getInventory(ResourceType.WOOD).getAmount()));
        stoneLabel.setText(String.valueOf(treasury.getInventory(ResourceType.STONE).getAmount()));
        ironLabel.setText(String.valueOf(treasury.getInventory(ResourceType.IRON).getAmount()));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (background != null) ((Graphics2D)g).drawImage(background, 0, 0, getWidth(), getHeight(), null);
    }
}
