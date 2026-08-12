package view;

import controller.GameInitializer;
import model.game.GameState;
import util.GameSaveManager;
import view.ui.MainMenuPanel;

import javax.swing.*;

public class MainFrame extends JFrame {

    private GameState gameState;
    private final GameSaveManager saveManager;

    public MainFrame() {
        this(new GameSaveManager(GameSaveManager.defaultSavePath()));
    }

    public MainFrame(GameSaveManager saveManager) {
        this.saveManager = saveManager;
        setTitle("Civilization VI - Java Version");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setUndecorated(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setResizable(false);
    }

    public void setGameState(GameState gameState) {
        this.gameState = gameState;
    }

    public GameSaveManager getSaveManager() {
        return saveManager;
    }

    public void startMenu() {
        MainMenuPanel mainMenuPanel = new MainMenuPanel(this);
        setContentPane(mainMenuPanel);
        revalidate();
        repaint();
        if (!isVisible()) setVisible(true);
    }

    public void launchGame() {
        if (gameState == null) throw new IllegalStateException("No game has been initialized");
        GameScreen gameScreen = new GameScreen(gameState, this);
        setContentPane(gameScreen);
        revalidate();
        repaint();
    }

    public void restartGame() {
        GameInitializer initializer = new GameInitializer();
        this.gameState = initializer.setupNewGame();
        launchGame();
    }
}
