package view.ui;

import controller.GameController;
import controller.TurnController;
import controller.action.ActionController;
import controller.action.SelectionManager;
import view.assets.AssetManager;
import view.input.MapInputListener;
import view.map.GameMapPanel;

import javax.swing.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

public class GameFrame extends JFrame {

    public GameFrame(GameController gameController, ActionController actionController) {
        setTitle("Civilization VI - Advanced Programming");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 800);
        setLocationRelativeTo(null);
        AssetManager.loadAllAssets();
        SelectionManager selectionManager = new SelectionManager();

        GameMapPanel mapPanel = new GameMapPanel(gameController.getGameMap(), actionController.getCameraManager(), selectionManager);
        mapPanel.setLayout(null);

        TurnController turnController = new TurnController(gameController);

        ProductionMenuPanel productionMenu = new ProductionMenuPanel(selectionManager);
        mapPanel.add(productionMenu);

        HUDPanel hudPanel = new HUDPanel(gameController, turnController, mapPanel);
        mapPanel.add(hudPanel);

        MapInputListener inputListener = new MapInputListener(mapPanel, actionController.getCameraManager(), selectionManager, productionMenu);
        mapPanel.addMouseListener(inputListener);
        mapPanel.addMouseMotionListener(inputListener);
        mapPanel.addMouseWheelListener(inputListener);

        mapPanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int menuWidth = 280;
                int hudHeight = 55;
                int mapWidth = mapPanel.getWidth();
                int mapHeight = mapPanel.getHeight();

                productionMenu.setBounds(mapWidth - menuWidth, 0, menuWidth, mapHeight);
                hudPanel.setBounds(0, 0, mapWidth - menuWidth, hudHeight);
            }
        });

        setContentPane(mapPanel);
        setVisible(true);
    }
}