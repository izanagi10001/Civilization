package client.lobby;

import org.junit.jupiter.api.Test;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyPlayerView;
import protocol.message.LobbyStateBroadcast;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyStateStoreTest {
    private static final Instant NOW = Instant.parse("2026-09-04T12:00:00Z");
    private static final String LOBBY = "10000000-0000-0000-0000-000000000001";
    private static final String HOST = "20000000-0000-0000-0000-000000000001";
    private static final String GUEST = "20000000-0000-0000-0000-000000000002";

    @Test
    void authoritativeMetadataAndMonotonicSnapshotsProduceUiCapabilities() {
        LobbyStateStore store = new LobbyStateStore();
        store.apply(new LobbyCommandResponse(LOBBY, "CREATE_LOBBY", "LOBBY_CREATED", 1,
                Map.of("playerId", HOST, "minimumPlayers", "2", "maximumPlayers", "4",
                        "availableMapIds", "BALANCED_PANGAEA,ISLAND_CHAINS")));

        assertTrue(store.apply(snapshot(1, false, false)));
        LobbyViewState waiting = store.current().orElseThrow();
        assertTrue(waiting.isLocalHost());
        assertFalse(waiting.canStart());
        assertEquals(List.of("BALANCED_PANGAEA", "ISLAND_CHAINS"), waiting.availableMapIds());
        assertEquals(4, waiting.maximumPlayers());

        assertFalse(store.apply(snapshot(1, true, true)));
        assertTrue(store.apply(snapshot(2, true, true)));
        assertTrue(store.current().orElseThrow().canStart());
    }

    @Test
    void successfulLeaveClearsLobbyStateButKeepsProtocolHandlingSafe() {
        LobbyStateStore store = new LobbyStateStore();
        store.apply(new LobbyCommandResponse(LOBBY, "JOIN_LOBBY", "LOBBY_JOINED", 1,
                Map.of("playerId", GUEST)));
        assertTrue(store.apply(snapshot(1, false, false)));

        store.apply(new LobbyCommandResponse(LOBBY, "LEAVE_LOBBY", "LOBBY_LEFT", 2, Map.of()));

        assertTrue(store.current().isEmpty());
    }

    private static LobbyStateBroadcast snapshot(long revision, boolean hostReady, boolean guestReady) {
        return new LobbyStateBroadcast(LOBBY, revision, "WAITING", NOW, HOST, "BALANCED_PANGAEA",
                List.of(new LobbyPlayerView(HOST, "Artemis", NOW, hostReady, true),
                        new LobbyPlayerView(GUEST, "Apollo", NOW.plusSeconds(1), guestReady, false)));
    }
}
