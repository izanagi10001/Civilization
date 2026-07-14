package view.ui;

import controller.GameController;
import controller.action.ActionController;
import view.assets.AssetManager;
import view.input.MapInputListener;
import view.map.GameMapPanel;

import javax.swing.*;
import java.awt.*;

public class GameFrame extends JFrame {

    public GameFrame(GameController gameController, ActionController actionController) {
        setTitle("Civilization VI - Advanced Programming");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setLayout(new BorderLayout());

        AssetManager.loadAllAssets();

        GameMapPanel mapPanel = new GameMapPanel(gameController.getGameMap(), actionController.getCameraManager());

        MapInputListener inputListener = new MapInputListener(mapPanel, actionController);
        mapPanel.addMouseListener(inputListener);
        mapPanel.addMouseMotionListener(inputListener);
        mapPanel.addMouseWheelListener(inputListener);

        add(mapPanel, BorderLayout.CENTER);

        setVisible(true);
    }
}