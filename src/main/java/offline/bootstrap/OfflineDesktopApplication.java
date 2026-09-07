package offline.bootstrap;

import audio.ClipBackgroundMusicService;
import audio.PreferencesAudioSettingsStore;
import controller.audio.AudioController;
import controller.mapeditor.MapEditorController;
import controller.session.LocalGameSessionFactory;
import util.GameSaveManager;
import util.save.MapDesignFileStore;
import view.MainFrame;
import view.assets.AssetManager;

import javax.swing.SwingUtilities;
import java.util.Objects;

public final class OfflineDesktopApplication {
    private static final String BACKGROUND_MUSIC_RESOURCE = "/audio/background_music.wav";

    private OfflineDesktopApplication() {
    }

    public static void launch() {
        launch(() -> {
        });
    }

    public static void launch(Runnable onlineLauncher) {
        Runnable openOnline = Objects.requireNonNull(onlineLauncher, "onlineLauncher");
        AssetManager.loadMenuAssets();
        AssetManager.loadGameAssets();
        SwingUtilities.invokeLater(() -> {
            GameSaveManager saves = GameSaveManager.createDefault();
            AudioController audio = new AudioController(
                    new PreferencesAudioSettingsStore(),
                    new ClipBackgroundMusicService(BACKGROUND_MUSIC_RESOURCE));
            LocalGameSessionFactory sessions = new LocalGameSessionFactory(saves);
            MapEditorController mapEditor = new MapEditorController(new MapDesignFileStore());
            MainFrame window = new MainFrame(saves, audio, sessions, mapEditor, openOnline);
            window.startMenu();
        });
    }
}
