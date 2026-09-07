package view.multiplayer;

import client.state.ClientState;
import client.state.ClientStateStore;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageFactory;
import protocol.message.MessageId;
import protocol.message.StateUpdateBroadcast;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendRequest;
import protocol.message.ChatSendResponse;
import protocol.message.SessionResumeRequest;
import protocol.message.SessionResumeResponse;
import protocol.message.BattleReportBroadcast;
import java.time.Instant;

import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwingInboundMessageDispatcherTest {
    @Test
    void messagesAreAppliedAsImmutableMonotonicStateAndDeliveredOnTheEdt() throws Exception {
        ClientStateStore store = new ClientStateStore();
        RecordingUiListener listener = new RecordingUiListener(3);
        SwingInboundMessageDispatcher dispatcher = new SwingInboundMessageDispatcher(store, listener);
        MessageFactory messages = new MessageFactory();
        var request = messages.actionRequest(new ActionRequest("END_TURN", Map.of()));
        LinkedHashMap<String, String> mutableState = new LinkedHashMap<>();
        mutableState.put("activePlayer", "p2");

        dispatcher.onMessage(messages.stateUpdate(
                new StateUpdateBroadcast(4, "TURN_ENDED", mutableState)));
        mutableState.put("hiddenEnemy", "should-not-leak");
        dispatcher.onMessage(messages.stateUpdate(
                new StateUpdateBroadcast(3, "STALE", Map.of("activePlayer", "p1"))));
        dispatcher.onMessage(messages.actionResponse(request,
                new ActionResponse("END_TURN", "ACCEPTED", Map.of())));
        dispatcher.onMessage(messages.error(request,
                new ErrorResponse("NOTICE", "Ready", false, Map.of())));

        assertTrue(listener.delivered.await(2, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
        });
        ClientState state = store.current().orElseThrow();
        assertEquals(4L, state.revision());
        assertEquals(Map.of("activePlayer", "p2"), state.visibleState());
        assertThrows(UnsupportedOperationException.class,
                () -> state.visibleState().put("turn", "5"));
        assertEquals(List.of("state:4", "response:END_TURN", "error:NOTICE"), listener.events);
        assertTrue(listener.edtChecks.stream().allMatch(Boolean::booleanValue));
        assertEquals(List.of(request.messageId(), request.messageId()), listener.correlations);
    }

    @Test
    void reconnectChatAndBattleNotificationsAreDeliveredOnTheEdt() throws Exception {
        CountDownLatch delivered = new CountDownLatch(4);
        List<String> events = new ArrayList<>();
        List<Boolean> edt = new ArrayList<>();
        MultiplayerMessageListener listener = new MultiplayerMessageListener() {
            @Override
            public void onSessionResumeResponse(SessionResumeResponse response, Optional<MessageId> correlation) {
                record("resume", events, edt, delivered);
            }

            @Override
            public void onChatSendResponse(ChatSendResponse response, Optional<MessageId> correlation) {
                record("chat-response", events, edt, delivered);
            }

            @Override
            public void onChatMessage(ChatMessageBroadcast message) {
                record("chat-message", events, edt, delivered);
            }

            @Override
            public void onBattleReport(BattleReportBroadcast report) {
                record("battle-report", events, edt, delivered);
            }
        };
        SwingInboundMessageDispatcher dispatcher = new SwingInboundMessageDispatcher(
                new ClientStateStore(), listener);
        MessageFactory messages = new MessageFactory();
        var resumeRequest = messages.sessionResumeRequest(new SessionResumeRequest(
                "player", "secure-reconnect-token-value-000001"));
        var chatRequest = messages.chatSendRequest(new ChatSendRequest("hello"));

        dispatcher.onMessage(messages.sessionResumeResponse(resumeRequest,
                new SessionResumeResponse("player", "match", 2, "SESSION_RESUMED")));
        dispatcher.onMessage(messages.chatSendResponse(chatRequest,
                new ChatSendResponse("chat", "CHAT_SENT")));
        dispatcher.onMessage(messages.chatMessage(new ChatMessageBroadcast("chat", Instant.now(),
                "match:one", "player", "Alice", "hello")));
        dispatcher.onMessage(messages.battleReport(new BattleReportBroadcast(
                "battle", Instant.now(), "match", 2, "first", "Alice", "second", "Bob",
                "UNIT_STACK", List.of("SWORDSMAN:6=6"), List.of("ARCHER:2=2"),
                List.of("6 vs 2 -> ATTACKER"), 0, 1, 0, List.of("unit"), false,
                "Alice attacked Bob.")));

        assertTrue(delivered.await(2, TimeUnit.SECONDS));
        assertEquals(List.of("resume", "chat-response", "chat-message", "battle-report"), events);
        assertTrue(edt.stream().allMatch(Boolean::booleanValue));
    }

    private static void record(String event, List<String> events, List<Boolean> edt, CountDownLatch delivered) {
        events.add(event);
        edt.add(SwingUtilities.isEventDispatchThread());
        delivered.countDown();
    }

    private static final class RecordingUiListener implements MultiplayerMessageListener {
        private final CountDownLatch delivered;
        private final List<String> events = new ArrayList<>();
        private final List<Boolean> edtChecks = new ArrayList<>();
        private final List<MessageId> correlations = new ArrayList<>();

        private RecordingUiListener(int expected) {
            delivered = new CountDownLatch(expected);
        }

        @Override
        public void onStateChanged(ClientState state) {
            record("state:" + state.revision(), Optional.empty());
        }

        @Override
        public void onActionResponse(ActionResponse response, Optional<MessageId> correlation) {
            record("response:" + response.action(), correlation);
        }

        @Override
        public void onError(ErrorResponse error, Optional<MessageId> correlation) {
            record("error:" + error.code(), correlation);
        }

        private void record(String event, Optional<MessageId> correlation) {
            events.add(event);
            edtChecks.add(SwingUtilities.isEventDispatchThread());
            correlation.ifPresent(correlations::add);
            delivered.countDown();
        }
    }
}
