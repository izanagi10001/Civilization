package audio;

public interface AudioSettingsStore {
    AudioSettings load();

    void save(AudioSettings settings);
}
