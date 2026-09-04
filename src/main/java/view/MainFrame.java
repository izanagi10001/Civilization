package view;

import controller.audio.AudioController;
import controller.session.LocalGameSession;
import controller.session.LocalGameSessionFactory;
import model.game.GameState;
import model.scenario.EvaluationScenario;
import util.GameSaveManager;
import view.save.SaveSlotDialogs;
import view.scenario.EvaluationScenarioDialog;
import view.settings.AudioSettingsDialog;
import view.ui.MainMenuPanel;
import view.mapeditor.MapEditorPanel;
import controller.mapeditor.MapEditorController;
import model.editor.MapDesign;

import javax.swing.*;
import java.awt.Component;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Objects;
import java.util.Optional;

public class MainFrame extends JFrame {
    private LocalGameSession gameSession;
    private final GameSaveManager saveManager;
    private final AudioController audioController;
    private final LocalGameSessionFactory sessions;
    private final MapEditorController mapEditorController;
    private final Runnable onlineLauncher;
    private EvaluationScenario activeScenario;

    public MainFrame(GameSaveManager saveManager, AudioController audioController,
                     LocalGameSessionFactory sessions, MapEditorController mapEditorController) {
        this(saveManager, audioController, sessions, mapEditorController, () -> {
        });
    }

    public MainFrame(GameSaveManager saveManager, AudioController audioController,
                     LocalGameSessionFactory sessions, MapEditorController mapEditorController,
                     Runnable onlineLauncher) {
        this.saveManager = Objects.requireNonNull(saveManager, "saveManager");
        this.audioController = Objects.requireNonNull(audioController, "audioController");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.mapEditorController = Objects.requireNonNull(mapEditorController, "mapEditorController");
        this.onlineLauncher = Objects.requireNonNull(onlineLauncher, "onlineLauncher");
        setTitle("Civilization VI - Java Version");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setUndecorated(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setResizable(false);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exitApplication();
            }
        });
    }

    public void setGameState(GameState gameState) {
        gameSession = sessions.resume(gameState);
        activeScenario = null;
        setTitle("Civilization VI - Java Version");
    }

    public void startMenu() {
        audioController.start();
        MainMenuPanel mainMenuPanel = new MainMenuPanel(this);
        setContentPane(mainMenuPanel);
        revalidate();
        repaint();
        if (!isVisible()) setVisible(true);
    }

    public void launchGame() {
        if (gameSession == null) throw new IllegalStateException("No game has been initialized");
        audioController.start();
        GameScreen gameScreen = new GameScreen(gameSession, this);
        setContentPane(gameScreen);
        revalidate();
        repaint();
    }

    public void startNewGame() {
        gameSession = sessions.newGame();
        activeScenario = null;
        setTitle("Civilization VI - Java Version");
        launchGame();
    }

    public void openMapEditor() {
        setContentPane(new MapEditorPanel(mapEditorController, this::startMenu, this::startEditedMapGame));
        revalidate();
        repaint();
    }

    public void openOnlineMultiplayer() {
        onlineLauncher.run();
    }

    private void startEditedMapGame(MapDesign design) {
        try {
            gameSession = sessions.newEditedMapGame(design);
            activeScenario = null;
            setTitle("Civilization VI - Custom Map");
            launchGame();
        } catch (RuntimeException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(),
                    "Custom Map Cannot Start", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void launchEvaluationScenario(EvaluationScenario scenario) {
        gameSession = sessions.newScenario(scenario);
        activeScenario = scenario;
        setTitle("Civilization VI - " + scenario.getDisplayName());
        launchGame();
        SwingUtilities.invokeLater(() -> EvaluationScenarioDialog.showBriefing(this, scenario));
    }

    public void restartGame() {
        if (activeScenario != null) {
            launchEvaluationScenario(activeScenario);
        } else {
            startNewGame();
        }
    }

    public boolean saveGame(Component parent, GameState state) {
        return SaveSlotDialogs.saveGame(parent, saveManager, state);
    }

    public void showSettings(Component parent) {
        AudioSettingsDialog.open(parent, audioController);
    }

    public void exitApplication() {
        audioController.close();
        dispose();
        System.exit(0);
    }

    public void loadGameFromMenu(Component parent) {
        SaveSlotDialogs.loadGame(parent, saveManager).ifPresent(loaded -> {
            setGameState(loaded);
            launchGame();
        });
    }

    public void loadGameFromPause(Component parent, GameState currentState) {
        Optional<GameState> selectedSave = SaveSlotDialogs.loadGame(parent, saveManager);
        if (selectedSave.isEmpty()) return;
        Object[] options = {"Save Current Game First", "Load Without Saving", "Cancel"};
        int choice = JOptionPane.showOptionDialog(
                parent,
                "Loading replaces the current game and discards unsaved progress.",
                "Confirm Load",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[0]
        );
        if (choice == 0 && !saveGame(parent, currentState)) return;
        if (choice != 0 && choice != 1) return;
        setGameState(selectedSave.get());
        launchGame();
    }
}
