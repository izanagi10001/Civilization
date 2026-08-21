package audio;

public interface BackgroundMusicService extends AutoCloseable {
    void playLoop();

    void apply(AudioSettings settings);

    boolean isAvailable();

    String getStatusMessage();

    @Override
    void close();
}
