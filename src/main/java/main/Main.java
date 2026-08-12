package main;

import view.MainFrame;
import view.assets.AssetManager;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        AssetManager.loadMenuAssets();
        AssetManager.loadGameAssets();
        SwingUtilities.invokeLater(() -> {
            MainFrame mainFrame = new MainFrame();
            mainFrame.startMenu();
        });
    }
}
