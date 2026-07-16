package view;

import controller.GameController;
import controller.TurnController;
import view.assets.AssetManager;
import view.ui.HUDPanel;
import view.ui.SlidingMenuPanel;

import javax.swing.*;
import java.awt.*;

public class GameScreen extends JLayeredPane {

    public GameScreen(GameController gameController) {
        TurnController turnController = new TurnController(gameController);

        AssetManager.loadGameAssets();

        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        setPreferredSize(screenSize);

        JPanel mapPlaceholder = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2d = (Graphics2D) g.create();
                g2d.setColor(new Color(15, 30, 45));
                g2d.fillRect(0, 0, getWidth(), getHeight());
                g2d.dispose();
            }
        };
        mapPlaceholder.setBounds(0, 0, screenSize.width, screenSize.height);

        HUDPanel hudPanel = new HUDPanel(gameController, turnController);
        hudPanel.setBounds(0, 0, screenSize.width, 70);

        SlidingMenuPanel sideMenu = new SlidingMenuPanel(screenSize.width, screenSize.height, 350);

        add(mapPlaceholder, JLayeredPane.DEFAULT_LAYER);
        add(hudPanel, JLayeredPane.PALETTE_LAYER);
        add(sideMenu, JLayeredPane.POPUP_LAYER);
    }
}