package view.ui;

import controller.GameController;
import controller.TurnController;
import model.resources.ResourceType;
import model.resources.Treasury;
import view.map.GameMapPanel;

import javax.swing.*;
import java.awt.*;

public class HUDPanel extends JPanel {

    private JLabel foodLabel;
    private JLabel woodLabel;
    private JLabel stoneLabel;
    private JLabel ironLabel;
    private JLabel turnLabel;
    private JLabel unitLabel;
    private JButton endTurnButton;

    private final GameController gameController;
    private final TurnController turnController;
    private final GameMapPanel gameMapPanel;

    public HUDPanel(GameController gameController, TurnController turnController, GameMapPanel gameMapPanel) {
        this.gameController = gameController;
        this.turnController = turnController;
        this.gameMapPanel = gameMapPanel;

        setLayout(new FlowLayout(FlowLayout.CENTER, 30, 10));
        setBackground(new Color(15, 25, 40, 240));
        setBorder(BorderFactory.createMatteBorder(0, 0, 3, 0, new Color(212, 175, 55)));

        turnLabel = createLabel("");
        foodLabel = createLabel("");
        woodLabel = createLabel("");
        stoneLabel = createLabel("");
        ironLabel = createLabel("");
        unitLabel = createLabel("");

        endTurnButton = new JButton("END TURN");
        endTurnButton.setBackground(new Color(200, 50, 50));
        endTurnButton.setForeground(Color.WHITE);
        endTurnButton.setFont(new Font("Arial", Font.BOLD, 14));
        endTurnButton.setFocusPainted(false);
        endTurnButton.setCursor(new Cursor(Cursor.HAND_CURSOR));

        endTurnButton.addActionListener(e -> {
            turnController.endTurn();
            updateHUD();
            gameMapPanel.repaint();
        });

        add(turnLabel);
        add(unitLabel);
        add(foodLabel);
        add(woodLabel);
        add(stoneLabel);
        add(ironLabel);
        add(Box.createHorizontalStrut(50));
        add(endTurnButton);

        updateHUD();
    }

    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Color.WHITE);
        label.setFont(new Font("Arial", Font.BOLD, 14));
        return label;
    }

    public void updateHUD() {
        turnLabel.setText("Turn: " + gameController.getCurrentTurn());

        int activeUnitCount = gameController.getActiveUnits().size();
        int maxUnitCap = gameController.getPlayerTownHall().getBaseUnitCap();
        unitLabel.setText("Units: " + activeUnitCount + "/" + maxUnitCap);

        Treasury treasury = gameController.getPlayerTownHall().getTreasury();

        int food = treasury.getInventory(ResourceType.FOOD).getAmount();
        int wood = treasury.getInventory(ResourceType.WOOD).getAmount();
        int stone = treasury.getInventory(ResourceType.STONE).getAmount();
        int iron = treasury.getInventory(ResourceType.IRON).getAmount();

        foodLabel.setText("Food: " + food);
        woodLabel.setText("Wood: " + wood);
        stoneLabel.setText("Stone: " + stone);
        ironLabel.setText("Iron: " + iron);
    }
}