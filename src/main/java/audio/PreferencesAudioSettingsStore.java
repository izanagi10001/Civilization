package audio;

import java.util.prefs.Preferences;

public final class PreferencesAudioSettingsStore implements AudioSettingsStore {
    private static final String MUSIC_VOLUME_KEY = "musicVolumePercent";
    private static final String MUSIC_MUTED_KEY = "musicMuted";

    private final Preferences preferences;

    public PreferencesAudioSettingsStore() {
        this(Preferences.userNodeForPackage(PreferencesAudioSettingsStore.class));
    }

    PreferencesAudioSettingsStore(Preferences preferences) {
        this.preferences = preferences;
    }

    @Override
    public AudioSettings load() {
        int storedVolume = preferences.getInt(
                MUSIC_VOLUME_KEY, AudioSettings.DEFAULT_MUSIC_VOLUME_PERCENT);
        int safeVolume = Math.max(0, Math.min(100, storedVolume));
        boolean muted = preferences.getBoolean(MUSIC_MUTED_KEY, false);
        return new AudioSettings(safeVolume, muted);
    }

    @Override
    public void save(AudioSettings settings) {
        preferences.putInt(MUSIC_VOLUME_KEY, settings.musicVolumePercent());
        preferences.putBoolean(MUSIC_MUTED_KEY, settings.musicMuted());
    }
}
