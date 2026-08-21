package controller.audio;

import audio.AudioSettings;
import audio.AudioSettingsStore;
import audio.BackgroundMusicService;
import audio.ClipBackgroundMusicService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioControllerTest {
    @Test
    void startsLoopWithPersistedSettings() {
        AudioSettings initial = new AudioSettings(35, true);
        InMemorySettingsStore store = new InMemorySettingsStore(initial);
        RecordingMusicService service = new RecordingMusicService();

        AudioController controller = new AudioController(store, service);
        controller.start();
        controller.start();

        assertEquals(initial, service.appliedSettings);
        assertEquals(1, service.playCount);
    }

    @Test
    void previewsWithoutPersistingAndSavesOnlyOnConfirmation() {
        AudioSettings initial = new AudioSettings(45, false);
        InMemorySettingsStore store = new InMemorySettingsStore(initial);
        RecordingMusicService service = new RecordingMusicService();
        AudioController controller = new AudioController(store, service);
        AudioSettings preview = new AudioSettings(20, true);

        controller.preview(preview);

        assertEquals(preview, service.appliedSettings);
        assertEquals(initial, store.settings);
        assertEquals(initial, controller.getSavedSettings());

        controller.save(preview);

        assertEquals(preview, store.settings);
        assertEquals(preview, controller.getSavedSettings());
    }

    @Test
    void rejectsInvalidVolumeAndClosesMusicService() {
        assertThrows(IllegalArgumentException.class, () -> new AudioSettings(-1, false));
        assertThrows(IllegalArgumentException.class, () -> new AudioSettings(101, false));
        RecordingMusicService service = new RecordingMusicService();
        AudioController controller = new AudioController(
                new InMemorySettingsStore(AudioSettings.defaults()), service);

        controller.close();

        assertTrue(service.closed);
        assertFalse(controller.isMusicAvailable());
    }

    @Test
    void missingMusicResourceDoesNotCrashApplicationStartup() {
        ClipBackgroundMusicService service = new ClipBackgroundMusicService("/audio/not-present.wav");

        service.playLoop();

        assertFalse(service.isAvailable());
        assertTrue(service.getStatusMessage().contains("not-present.wav"));
    }

    private static final class InMemorySettingsStore implements AudioSettingsStore {
        private AudioSettings settings;

        private InMemorySettingsStore(AudioSettings settings) {
            this.settings = settings;
        }

        @Override
        public AudioSettings load() {
            return settings;
        }

        @Override
        public void save(AudioSettings settings) {
            this.settings = settings;
        }
    }

    private static final class RecordingMusicService implements BackgroundMusicService {
        private AudioSettings appliedSettings;
        private int playCount;
        private boolean closed;

        @Override
        public void playLoop() {
            playCount++;
        }

        @Override
        public void apply(AudioSettings settings) {
            appliedSettings = settings;
        }

        @Override
        public boolean isAvailable() {
            return !closed;
        }

        @Override
        public String getStatusMessage() {
            return "Ready";
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
