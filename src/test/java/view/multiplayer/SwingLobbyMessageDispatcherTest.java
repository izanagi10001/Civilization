package view.multiplayer;

import client.lobby.LobbyStateStore;
import client.lobby.LobbyViewState;
import client.state.ClientStateStore;
import org.junit.jupiter.api.Test;
import protocol.message.LobbyCommandResponse;
import protocol.message.LobbyPlayerView;
import protocol.message.LobbyStateBroadcast;
import protocol.message.MessageFactory;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwingLobbyMessageDispatcherTest {
    @Test
    void lobbyResponsesAndFreshSnapshotsReachTheUiOnTheEdt() throws Exception {
        CountDownLatch delivered = new CountDownLatch(2);
        RecordingListener listener = new RecordingListener(delivered);
        LobbyStateStore lobbyStates = new LobbyStateStore();
        SwingInboundMessageDispatcher dispatcher = new SwingInboundMessageDispatcher(
                new ClientStateStore(), lobbyStates, listener);
        MessageFactory messages = new MessageFactory();
        String lobbyId = "10000000-0000-0000-0000-000000000001";
        String playerId = "20000000-0000-0000-0000-000000000001";
        var command = messages.lobbyCommandResponse(
                messages.lobbyCreateRequest(new protocol.message.LobbyCreateRequest("Artemis")),
                new LobbyCommandResponse(lobbyId, "CREATE_LOBBY", "LOBBY_CREATED", 1,
                        Map.of("playerId", playerId, "minimumPlayers", "2", "maximumPlayers", "4",
                                "availableMapIds", "BALANCED_PANGAEA")));
        LobbyStateBroadcast state = new LobbyStateBroadcast(lobbyId, 1, "WAITING", Instant.now(),
                playerId, "", List.of(new LobbyPlayerView(playerId, "Artemis", Instant.now(), false, true)));

        dispatcher.onMessage(command);
        dispatcher.onMessage(messages.lobbyState(state));
        dispatcher.onMessage(messages.lobbyState(state));

        assertTrue(delivered.await(2, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
        });
        assertEquals(1, listener.commandCount);
        assertEquals(1, listener.stateCount);
        assertTrue(listener.onEdt);
        assertEquals(playerId, listener.lastState.localPlayerId());
    }

    private static final class RecordingListener implements MultiplayerMessageListener {
        private final CountDownLatch delivered;
        private int commandCount;
        private int stateCount;
        private boolean onEdt = true;
        private LobbyViewState lastState;

        private RecordingListener(CountDownLatch delivered) {
            this.delivered = delivered;
        }

        @Override
        public void onLobbyCommandResponse(LobbyCommandResponse response,
                                           Optional<protocol.message.MessageId> correlation) {
            commandCount++;
            recordThread();
        }

        @Override
        public void onLobbyStateChanged(LobbyViewState state) {
            stateCount++;
            lastState = state;
            recordThread();
        }

        private void recordThread() {
            onEdt &= SwingUtilities.isEventDispatchThread();
            delivered.countDown();
        }
    }
}
