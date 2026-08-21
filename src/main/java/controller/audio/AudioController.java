package controller.audio;

import audio.AudioSettings;
import audio.AudioSettingsStore;
import audio.BackgroundMusicService;

public final class AudioController implements AutoCloseable {
    private final AudioSettingsStore settingsStore;
    private final BackgroundMusicService musicService;
    private AudioSettings savedSettings;
    private boolean started;

    public AudioController(AudioSettingsStore settingsStore, BackgroundMusicService musicService) {
        if (settingsStore == null || musicService == null) {
            throw new IllegalArgumentException("Audio dependencies are required");
        }
        this.settingsStore = settingsStore;
        this.musicService = musicService;
        savedSettings = settingsStore.load();
        musicService.apply(savedSettings);
    }

    public void start() {
        if (started) return;
        started = true;
        musicService.playLoop();
    }

    public AudioSettings getSavedSettings() {
        return savedSettings;
    }

    public void preview(AudioSettings settings) {
        musicService.apply(settings);
    }

    public void save(AudioSettings settings) {
        if (settings == null) throw new IllegalArgumentException("Audio settings are required");
        savedSettings = settings;
        settingsStore.save(settings);
        musicService.apply(settings);
    }

    public boolean isMusicAvailable() {
        return musicService.isAvailable();
    }

    public String getStatusMessage() {
        return musicService.getStatusMessage();
    }

    @Override
    public void close() {
        musicService.close();
    }
}
