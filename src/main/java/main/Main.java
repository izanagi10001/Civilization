package main;

import controller.GameController;
import controller.GameInitializer;
import view2.MainFrame;
import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameInitializer initializer = new GameInitializer();
            GameController controller = initializer.setupNewGame();
            new MainFrame(controller);
        });
    }
}