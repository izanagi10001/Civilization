package view;

import controller.GameController;
import view.ui.MainMenuPanel;

import javax.swing.*;

public class MainFrame extends JFrame {

    private final GameController gameController;

    public MainFrame(GameController gameController) {
        this.gameController = gameController;

        setTitle("Civilization VI - Java Version");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setUndecorated(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setResizable(false);
    }

    public void startMenu() {
        MainMenuPanel mainMenuPanel = new MainMenuPanel(this::launchGame);
        setContentPane(mainMenuPanel);
        revalidate();
        repaint();
        setVisible(true);
    }

    private void launchGame() {
        GameScreen gameScreen = new GameScreen(gameController);
        setContentPane(gameScreen);
        revalidate();
        repaint();
    }
}