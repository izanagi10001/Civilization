package client.bootstrap;

import audio.ClipBackgroundMusicService;
import audio.PreferencesAudioSettingsStore;
import controller.audio.AudioController;
import controller.session.LocalGameSessionFactory;
import util.GameSaveManager;
import view.MainFrame;
import view.assets.AssetManager;
import controller.mapeditor.MapEditorController;
import util.save.MapDesignFileStore;

import javax.swing.SwingUtilities;

public final class DesktopApplication {
    private static final String BACKGROUND_MUSIC_RESOURCE = "/audio/background_music.wav";

    private DesktopApplication() {
    }

    public static void launch() {
        AssetManager.loadMenuAssets();
        AssetManager.loadGameAssets();
        SwingUtilities.invokeLater(() -> {
            GameSaveManager saves = GameSaveManager.createDefault();
            AudioController audio = new AudioController(
                    new PreferencesAudioSettingsStore(),
                    new ClipBackgroundMusicService(BACKGROUND_MUSIC_RESOURCE));
            LocalGameSessionFactory sessions = new LocalGameSessionFactory(saves);
            MapEditorController mapEditor = new MapEditorController(new MapDesignFileStore());
            MainFrame window = new MainFrame(saves, audio, sessions, mapEditor);
            window.startMenu();
        });
    }
}
