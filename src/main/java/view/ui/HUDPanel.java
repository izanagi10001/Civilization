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

    public HUDPanel(GameController gameController, TurnController turnController) {
        this.gameController = gameController;
        this.turnController = turnController;

        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
        setBorder(BorderFactory.createEmptyBorder(5, 20, 5, 20));

        turnLabel = createTextLabel("Turn: 1");
        unitLabel = createTextLabel("Units: 0/0");
        foodLabel = createTextLabel("0");
        woodLabel = createTextLabel("0");
        stoneLabel = createTextLabel("0");
        ironLabel = createTextLabel("0");

        add(turnLabel);
        add(Box.createRigidArea(new Dimension(30, 0)));
        add(unitLabel);
        add(Box.createHorizontalGlue());

        add(createResourceComponent("ICON_FOOD", foodLabel));
        add(Box.createRigidArea(new Dimension(25, 0)));
        add(createResourceComponent("ICON_WOOD", woodLabel));
        add(Box.createRigidArea(new Dimension(25, 0)));
        add(createResourceComponent("ICON_STONE", stoneLabel));
        add(Box.createRigidArea(new Dimension(25, 0)));
        add(createResourceComponent("ICON_IRON", ironLabel));

        add(Box.createRigidArea(new Dimension(40, 0)));

        CustomButton endTurnBtn = new CustomButton("", AssetManager.getAsset("BUTTON_END_TURN"), 200, 55);
        endTurnBtn.addActionListener(e -> {
            turnController.endTurn();
            refreshHUD();
        });
        add(endTurnBtn);

        refreshHUD();
    }

    private JLabel createTextLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(new Color(240, 240, 230));
        label.setFont(new Font("Serif", Font.BOLD, 18));
        return label;
    }

    private JPanel createResourceComponent(String assetKey, JLabel textLabel) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        panel.setOpaque(false);
        BufferedImage iconImg = AssetManager.getAsset(assetKey);
        if (iconImg != null) {
            Image scaledImg = iconImg.getScaledInstance(35, 35, Image.SCALE_SMOOTH);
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
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(new Color(15, 20, 25, 200));
        g2d.fillRoundRect(5, 5, getWidth() - 10, getHeight() - 10, 15, 15);
        g2d.setStroke(new BasicStroke(2));
        g2d.setColor(new Color(212, 175, 55, 150));
        g2d.drawRoundRect(5, 5, getWidth() - 10, getHeight() - 10, 15, 15);
        g2d.dispose();
    }
}