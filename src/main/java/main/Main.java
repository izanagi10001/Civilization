package main;

import controller.GameController;
import controller.GameInitializer;
import controller.action.ActionController;
import view.ui.GameFrame;

import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameInitializer initializer = new GameInitializer();
            GameController gameController = initializer.setupNewGame();

            ActionController actionController = new ActionController(gameController);

            new GameFrame(gameController, actionController);
        });
    }
}