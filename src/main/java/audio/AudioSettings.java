package audio;

public record AudioSettings(int musicVolumePercent, boolean musicMuted) {
    public static final int DEFAULT_MUSIC_VOLUME_PERCENT = 45;

    public AudioSettings {
        if (musicVolumePercent < 0 || musicVolumePercent > 100) {
            throw new IllegalArgumentException("Music volume must be between 0 and 100");
        }
    }

    public static AudioSettings defaults() {
        return new AudioSettings(DEFAULT_MUSIC_VOLUME_PERCENT, false);
    }
}
