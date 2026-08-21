package view;

import audio.ClipBackgroundMusicService;
import audio.PreferencesAudioSettingsStore;
import controller.GameInitializer;
import controller.audio.AudioController;
import controller.scenario.EvaluationScenarioFactory;
import model.game.GameState;
import model.scenario.EvaluationScenario;
import util.GameSaveManager;
import view.save.SaveSlotDialogs;
import view.scenario.EvaluationScenarioDialog;
import view.settings.AudioSettingsDialog;
import view.ui.MainMenuPanel;

import javax.swing.*;
import java.awt.Component;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Optional;

public class MainFrame extends JFrame {
    private static final String BACKGROUND_MUSIC_RESOURCE = "/audio/background_music.wav";

    private GameState gameState;
    private final GameSaveManager saveManager;
    private final AudioController audioController;
    private EvaluationScenario activeScenario;

    public MainFrame() {
        this(GameSaveManager.createDefault());
    }

    public MainFrame(GameSaveManager saveManager) {
        this(saveManager, new AudioController(
                new PreferencesAudioSettingsStore(),
                new ClipBackgroundMusicService(BACKGROUND_MUSIC_RESOURCE)));
    }

    MainFrame(GameSaveManager saveManager, AudioController audioController) {
        this.saveManager = saveManager;
        this.audioController = audioController;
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
        this.gameState = gameState;
        activeScenario = null;
        setTitle("Civilization VI - Java Version");
    }

    public GameSaveManager getSaveManager() {
        return saveManager;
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
        if (gameState == null) throw new IllegalStateException("No game has been initialized");
        audioController.start();
        GameScreen gameScreen = new GameScreen(gameState, this);
        setContentPane(gameScreen);
        revalidate();
        repaint();
    }

    public void startNewGame() {
        setGameState(new GameInitializer().setupNewGame());
        launchGame();
    }

    public void launchEvaluationScenario(EvaluationScenario scenario) {
        GameState scenarioState = new EvaluationScenarioFactory().create(scenario);
        activeScenario = scenario;
        gameState = scenarioState;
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
