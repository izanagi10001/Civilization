package audio;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.net.URL;

public final class ClipBackgroundMusicService implements BackgroundMusicService {
    private final String resourcePath;
    private AudioSettings settings = AudioSettings.defaults();
    private Clip clip;
    private boolean loadingAttempted;
    private String statusMessage = "Background music has not started yet.";

    public ClipBackgroundMusicService(String resourcePath) {
        if (resourcePath == null || !resourcePath.startsWith("/")) {
            throw new IllegalArgumentException("Audio resource path must start with /");
        }
        this.resourcePath = resourcePath;
    }

    @Override
    public synchronized void playLoop() {
        loadClipIfNeeded();
        if (clip == null) return;
        applyGain();
        if (!clip.isRunning()) {
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            clip.start();
        }
    }

    @Override
    public synchronized void apply(AudioSettings settings) {
        if (settings == null) throw new IllegalArgumentException("Audio settings are required");
        this.settings = settings;
        if (clip != null) applyGain();
    }

    @Override
    public synchronized boolean isAvailable() {
        return clip != null;
    }

    @Override
    public synchronized String getStatusMessage() {
        return statusMessage;
    }

    @Override
    public synchronized void close() {
        if (clip == null) return;
        clip.stop();
        clip.close();
        clip = null;
    }

    private void loadClipIfNeeded() {
        if (loadingAttempted || clip != null) return;
        loadingAttempted = true;
        URL resource = ClipBackgroundMusicService.class.getResource(resourcePath);
        if (resource == null) {
            statusMessage = "Music file is missing: " + resourcePath;
            return;
        }
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(resource)) {
            Clip loadedClip = AudioSystem.getClip();
            loadedClip.open(stream);
            clip = loadedClip;
            statusMessage = "Background music is ready.";
        } catch (Exception failure) {
            statusMessage = "Music could not be played: " + readableMessage(failure);
        }
    }

    private void applyGain() {
        if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            statusMessage = "The current audio device does not support volume control.";
            return;
        }
        FloatControl gainControl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
        float gain;
        if (settings.musicMuted() || settings.musicVolumePercent() == 0) {
            gain = gainControl.getMinimum();
        } else {
            gain = (float) (20.0 * Math.log10(settings.musicVolumePercent() / 100.0));
            gain = Math.max(gainControl.getMinimum(), Math.min(gainControl.getMaximum(), gain));
        }
        gainControl.setValue(gain);
    }

    private String readableMessage(Exception failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? failure.getClass().getSimpleName() : message;
    }
}
