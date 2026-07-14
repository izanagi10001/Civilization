package view.ui;

import controller.GameController;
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

        ProductionMenuPanel productionMenu = new ProductionMenuPanel(selectionManager);
        mapPanel.add(productionMenu);

        MapInputListener inputListener = new MapInputListener(mapPanel, actionController.getCameraManager(), selectionManager, productionMenu);
        mapPanel.addMouseListener(inputListener);
        mapPanel.addMouseMotionListener(inputListener);
        mapPanel.addMouseWheelListener(inputListener);

        mapPanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int menuWidth = 280;
                int menuHeight = mapPanel.getHeight();
                int x = mapPanel.getWidth() - menuWidth;
                int y = 0;
                productionMenu.setBounds(x, y, menuWidth, menuHeight);
            }
        });

        setContentPane(mapPanel);
        setVisible(true);
    }
}