package view.multiplayer;

import client.controller.LobbyUiActions;
import client.lobby.LobbyPlayerState;
import client.lobby.LobbyViewState;
import client.lobby.LobbyViewStatus;
import client.network.SendReceipt;
import client.network.SendStatus;
import org.junit.jupiter.api.Test;
import protocol.message.MessageId;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyPanelTest {
    private static final Instant NOW = Instant.parse("2026-09-04T12:00:00Z");
    private static final String HOST = "host-player";
    private static final String GUEST = "guest-player";

    @Test
    void hostControlsReflectOnlyTheLatestAuthoritativeLobbyState() throws Exception {
        AtomicReference<LobbyPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            LobbyPanel view = new LobbyPanel(new NoopActions());
            view.render(state(HOST, true, true));
            panel.set(view);
        });

        assertEquals(2, panel.get().displayedPlayerCount());
        assertTrue(panel.get().isMapSelectionEnabled());
        assertTrue(panel.get().isStartActionVisible());
        assertTrue(panel.get().isStartActionEnabled());
    }

    @Test
    void nonHostNeverReceivesMapOrStartAuthorityFromTheView() throws Exception {
        AtomicReference<LobbyPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            LobbyPanel view = new LobbyPanel(new NoopActions());
            view.render(state(GUEST, true, true));
            panel.set(view);
        });

        assertFalse(panel.get().isMapSelectionEnabled());
        assertFalse(panel.get().isStartActionVisible());
    }

    private static LobbyViewState state(String localPlayer, boolean hostReady, boolean guestReady) {
        return new LobbyViewState("lobby-id", 4, LobbyViewStatus.WAITING, NOW, localPlayer, HOST,
                Optional.of("BALANCED_PANGAEA"), List.of("BALANCED_PANGAEA", "ISLAND_CHAINS"),
                2, 4, List.of(
                new LobbyPlayerState(HOST, "Artemis", NOW, hostReady, true),
                new LobbyPlayerState(GUEST, "Apollo", NOW.plusSeconds(1), guestReady, false)));
    }

    private static final class NoopActions implements LobbyUiActions {
        @Override
        public SendReceipt leave(String lobbyId) {
            return accepted();
        }

        @Override
        public SendReceipt setReady(String lobbyId, boolean ready) {
            return accepted();
        }

        @Override
        public SendReceipt selectMap(String lobbyId, String mapId) {
            return accepted();
        }

        @Override
        public SendReceipt start(String lobbyId) {
            return accepted();
        }

        private static SendReceipt accepted() {
            return new SendReceipt(MessageId.create(), SendStatus.QUEUED, 0, "queued");
        }
    }
}
