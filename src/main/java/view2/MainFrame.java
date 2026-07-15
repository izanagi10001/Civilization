package view2;

import controller.GameController;
import javax.swing.*;

public class MainFrame extends JFrame {

    private final GameController gameController;

    public MainFrame(GameController gameController) {
        this.gameController = gameController;
        setTitle("Civilization VI");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 800);
        setLocationRelativeTo(null);

        showMainMenu();

        setVisible(true);
    }

    public void showMainMenu() {
        MainMenuPanel mainMenu = new MainMenuPanel(() -> showGamePanel());
        setContentPane(mainMenu);
        revalidate();
        repaint();
    }

    public void showGamePanel() {
        GamePanel gamePanel = new GamePanel(gameController.getGameMap());
        setContentPane(gamePanel);
        revalidate();
        repaint();
    }
}