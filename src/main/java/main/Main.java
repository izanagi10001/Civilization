package main;

import controller.GameController;
import controller.GameInitializer;
import view.MainFrame;
import view.assets.AssetManager;

import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        AssetManager.loadMenuAssets();

        SwingUtilities.invokeLater(() -> {
            GameInitializer initializer = new GameInitializer();
            GameController controller = initializer.setupNewGame();

            MainFrame mainFrame = new MainFrame(controller);
            mainFrame.startMenu();
        });
    }
}