package view.ui;

import controller.GameController;
import controller.TurnController;
import model.resources.ResourceType;
import view.assets.AssetManager;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class HUDPanel extends JPanel {

    private final GameController gameController;
    private final TurnController turnController;
    private final JLabel foodLabel;
    private final JLabel woodLabel;
    private final JLabel stoneLabel;
    private final JLabel ironLabel;
    private final JLabel turnLabel;
    private final JLabel unitLabel;
    private final BufferedImage background;

    public HUDPanel(GameController gameController, TurnController turnController) {
        this.gameController = gameController;
        this.turnController = turnController;
        this.background = AssetManager.getAsset("HUD_BG");

        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(22, 35, 18, 30));

        JPanel statsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 25, 10));
        statsPanel.setOpaque(false);

        turnLabel = createTextLabel("Turn: 1");
        unitLabel = createTextLabel("Units: 0/0");
        foodLabel = createTextLabel("0");
        woodLabel = createTextLabel("0");
        stoneLabel = createTextLabel("0");
        ironLabel = createTextLabel("0");

        statsPanel.add(turnLabel);
        statsPanel.add(Box.createRigidArea(new Dimension(10, 0)));
        statsPanel.add(unitLabel);
        statsPanel.add(Box.createRigidArea(new Dimension(50, 0)));
        statsPanel.add(createResourceComponent("ICON_FOOD", foodLabel));
        statsPanel.add(createResourceComponent("ICON_WOOD", woodLabel));
        statsPanel.add(createResourceComponent("ICON_STONE", stoneLabel));
        statsPanel.add(createResourceComponent("ICON_IRON", ironLabel));

        add(statsPanel, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 5));
        btnPanel.setOpaque(false);

        CustomButton endTurnBtn = new CustomButton("", AssetManager.getAsset("BUTTON_END_TURN"), 210, 65);
        endTurnBtn.addActionListener(e -> {
            turnController.endTurn();
            refreshHUD();
        });

        btnPanel.add(endTurnBtn);
        add(btnPanel, BorderLayout.EAST);

        refreshHUD();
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
            Image scaledImg = iconImg.getScaledInstance(40, 40, Image.SCALE_SMOOTH);
            JLabel iconLabel = new JLabel(new ImageIcon(scaledImg));
            panel.add(iconLabel);
        }
        panel.add(textLabel);
        return panel;
    }

    public void refreshHUD() {
        turnLabel.setText("Turn: " + gameController.getCurrentTurn());
        int currentUnits = gameController.getActiveUnits().size();
        int maxCap = gameController.getPlayerTownHall().getBaseUnitCap();
        unitLabel.setText("Units: " + currentUnits + " / " + maxCap);

        var treasury = gameController.getPlayerTownHall().getTreasury();
        foodLabel.setText(String.valueOf(treasury.getInventory(ResourceType.FOOD).getAmount()));
        woodLabel.setText(String.valueOf(treasury.getInventory(ResourceType.WOOD).getAmount()));
        stoneLabel.setText(String.valueOf(treasury.getInventory(ResourceType.STONE).getAmount()));
        ironLabel.setText(String.valueOf(treasury.getInventory(ResourceType.IRON).getAmount()));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (background != null) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(background, 0, 0, getWidth(), getHeight(), null);
            g2d.dispose();
        }
    }
}