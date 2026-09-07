package protocol.json;

import org.junit.jupiter.api.Test;
import protocol.ProtocolVersion;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.MessageKind;
import protocol.message.MessageType;
import protocol.message.StateUpdateBroadcast;
import protocol.message.ChatMessageBroadcast;
import protocol.message.ChatSendRequest;
import protocol.message.ChatSendResponse;
import protocol.message.SessionResumeRequest;
import protocol.message.SessionResumeResponse;
import protocol.message.BattleReportBroadcast;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageCodecTest {
    private static final Instant NOW = Instant.parse("2026-09-04T08:15:30Z");
    private final MessageCodec codec = new MessageCodec();

    @Test
    void actionRequestRoundTripsWithPortableMetadata() throws Exception {
        MessageFactory factory = factory(
                "6a517689-889d-42cb-b81b-91de0d9d1e17"
        );
        MessageEnvelope<ActionRequest> original = factory.actionRequest(
                new ActionRequest("MOVE_UNIT", Map.of("unitId", "unit-7", "target", "3,5"))
        );

        String json = codec.encode(original);
        MessageEnvelope<ActionRequest> decoded = codec.decode(json, ActionRequest.class);

        assertEquals(original, decoded);
        assertEquals(ProtocolVersion.CURRENT, decoded.protocolVersion());
        assertEquals(MessageKind.REQUEST, decoded.kind());
        assertEquals(MessageType.ACTION_REQUEST, decoded.type());
        assertTrue(decoded.correlation().isEmpty());
        assertTrue(json.contains("\"messageId\":\"6a517689-889d-42cb-b81b-91de0d9d1e17\""));
        assertTrue(json.contains("\"createdAt\":\"2026-09-04T08:15:30Z\""));
        assertFalse(json.contains("model.game.GameState"));
    }

    @Test
    void responsesErrorsAndBroadcastsPreserveTheirCorrelationRules() throws Exception {
        MessageFactory factory = factory(
                "10000000-0000-0000-0000-000000000001",
                "10000000-0000-0000-0000-000000000002",
                "10000000-0000-0000-0000-000000000003",
                "10000000-0000-0000-0000-000000000004",
                "10000000-0000-0000-0000-000000000005"
        );
        MessageEnvelope<ActionRequest> request = factory.actionRequest(
                new ActionRequest("END_TURN", Map.of())
        );
        MessageEnvelope<ActionResponse> response = factory.actionResponse(request,
                new ActionResponse("END_TURN", "ACCEPTED", Map.of("turn", "12")));
        MessageEnvelope<ErrorResponse> error = factory.error(request,
                new ErrorResponse("NOT_ACTIVE_PLAYER", "It is not your turn.", false, Map.of("active", "p2")));
        MessageEnvelope<StateUpdateBroadcast> independentBroadcast = factory.stateUpdate(
                new StateUpdateBroadcast(18, "TURN_ADVANCED", Map.of("activePlayer", "p2"))
        );
        MessageEnvelope<StateUpdateBroadcast> correlatedBroadcast = factory.stateUpdate(request,
                new StateUpdateBroadcast(19, "ACTION_APPLIED", Map.of("unit", "u7"))
        );

        assertEquals(response, codec.decode(codec.encode(response), ActionResponse.class));
        assertEquals(error, codec.decode(codec.encode(error), ErrorResponse.class));
        assertEquals(independentBroadcast,
                codec.decode(codec.encode(independentBroadcast), StateUpdateBroadcast.class));
        assertEquals(correlatedBroadcast,
                codec.decode(codec.encode(correlatedBroadcast), StateUpdateBroadcast.class));
        assertEquals(request.messageId(), response.correlation().orElseThrow());
        assertEquals(request.messageId(), error.correlation().orElseThrow());
        assertTrue(independentBroadcast.correlation().isEmpty());
        assertEquals(request.messageId(), correlatedBroadcast.correlation().orElseThrow());
    }

    @Test
    void payloadMapsAreDefensiveAndImmutable() {
        Map<String, String> source = new java.util.LinkedHashMap<>();
        source.put("unitId", "u1");
        ActionRequest request = new ActionRequest("MOVE_UNIT", source);

        source.put("unitId", "changed");

        assertEquals("u1", request.arguments().get("unitId"));
        assertThrows(UnsupportedOperationException.class,
                () -> request.arguments().put("target", "2,3"));
        assertThrows(IllegalArgumentException.class,
                () -> new ActionRequest("move unit", Map.of()));
        Map<String, String> invalid = new HashMap<>();
        invalid.put("key", null);
        assertThrows(NullPointerException.class,
                () -> new ErrorResponse("INVALID", "message", false, invalid));
    }

    @Test
    void malformedAndStructurallyInvalidMessagesAreRejectedPrecisely() {
        assertError(ProtocolErrorCode.EMPTY_MESSAGE, " ");
        assertError(ProtocolErrorCode.MALFORMED_JSON, "{");
        assertError(ProtocolErrorCode.INVALID_ENVELOPE, "[]");

        String valid = codec.encode(factory("20000000-0000-0000-0000-000000000001")
                .actionRequest(new ActionRequest("MOVE_UNIT", Map.of())));
        assertError(ProtocolErrorCode.UNSUPPORTED_VERSION,
                valid.replace("\"protocolVersion\":1", "\"protocolVersion\":99"));
        assertError(ProtocolErrorCode.INVALID_ENVELOPE,
                valid.replace("\"protocolVersion\":1", "\"protocolVersion\":1.5"));
        assertError(ProtocolErrorCode.UNKNOWN_MESSAGE_KIND,
                valid.replace("\"kind\":\"REQUEST\"", "\"kind\":\"COMMAND\""));
        assertError(ProtocolErrorCode.UNKNOWN_MESSAGE_TYPE,
                valid.replace("\"type\":\"ACTION_REQUEST\"", "\"type\":\"SECRET_STATE\""));
        assertError(ProtocolErrorCode.KIND_TYPE_MISMATCH,
                valid.replace("\"kind\":\"REQUEST\"", "\"kind\":\"BROADCAST\""));
        assertError(ProtocolErrorCode.INVALID_PAYLOAD,
                valid.replace("\"arguments\":{}", "\"arguments\":{},\"gameState\":{}"));
        assertError(ProtocolErrorCode.INVALID_ENVELOPE,
                valid.substring(0, valid.length() - 1) + ",\"hidden\":true}");
        assertError(ProtocolErrorCode.INVALID_ENVELOPE,
                valid.replace("\"correlationId\":null,", ""));
    }

    @Test
    void typedDecodeRejectsAValidMessageOfAnotherPayloadType() {
        String json = codec.encode(factory("30000000-0000-0000-0000-000000000001")
                .stateUpdate(new StateUpdateBroadcast(1, "MATCH_STARTED", Map.of())));

        ProtocolDecodingException exception = assertThrows(ProtocolDecodingException.class,
                () -> codec.decode(json, ActionRequest.class));

        assertEquals(ProtocolErrorCode.PAYLOAD_TYPE_MISMATCH, exception.code());
    }

    @Test
    void reconnectAndChatMessagesRoundTripWithoutDomainObjects() throws Exception {
        MessageFactory factory = new MessageFactory();
        var resumeRequest = factory.sessionResumeRequest(new SessionResumeRequest(
                "player-1", "secure-reconnect-token-value-000001"));
        var resumeResponse = factory.sessionResumeResponse(resumeRequest,
                new SessionResumeResponse("player-1", "match-1", 8, "SESSION_RESUMED"));
        var chatRequest = factory.chatSendRequest(new ChatSendRequest("Hello everyone"));
        var chatResponse = factory.chatSendResponse(chatRequest,
                new ChatSendResponse("chat-1", "CHAT_SENT"));
        var chatBroadcast = factory.chatMessage(new ChatMessageBroadcast("chat-1", NOW,
                "match:match-1", "player-1", "Alice", "Hello everyone"));

        assertEquals(resumeRequest, codec.decode(codec.encode(resumeRequest), SessionResumeRequest.class));
        assertEquals(resumeResponse, codec.decode(codec.encode(resumeResponse), SessionResumeResponse.class));
        assertEquals(chatRequest, codec.decode(codec.encode(chatRequest), ChatSendRequest.class));
        assertEquals(chatResponse, codec.decode(codec.encode(chatResponse), ChatSendResponse.class));
        assertEquals(chatBroadcast, codec.decode(codec.encode(chatBroadcast), ChatMessageBroadcast.class));
        assertFalse(codec.encode(chatBroadcast).contains("GameState"));
    }

    @Test
    void chatRejectsBlankAndOversizedPayloads() {
        assertThrows(IllegalArgumentException.class, () -> new ChatSendRequest("   "));
        assertThrows(IllegalArgumentException.class, () -> new ChatSendRequest("x".repeat(501)));
    }

    @Test
    void battleReportRoundTripsAsAStandaloneFilteredBroadcast() throws Exception {
        BattleReportBroadcast report = new BattleReportBroadcast(
                "battle-1", NOW, "match-1", 4, "player-1", "Alice",
                "player-2", "Bob", "UNIT_STACK", List.of("SWORDSMAN:6=6"),
                List.of("ARCHER:3=3"), List.of("6 vs 3 -> ATTACKER"),
                0, 1, 0, List.of("unit-2"), false, "Alice won the comparison.");
        var envelope = new MessageFactory().battleReport(report);

        var decoded = codec.decode(codec.encode(envelope), BattleReportBroadcast.class);

        assertEquals(envelope, decoded);
        assertEquals(MessageType.BATTLE_REPORT_BROADCAST, decoded.type());
        assertTrue(decoded.correlation().isEmpty());
        assertFalse(codec.encode(envelope).contains("GameState"));
    }

    private void assertError(ProtocolErrorCode code, String json) {
        ProtocolDecodingException exception = assertThrows(ProtocolDecodingException.class,
                () -> codec.decode(json));
        assertEquals(code, exception.code());
    }

    private static MessageFactory factory(String... identifiers) {
        ArrayDeque<UUID> values = new ArrayDeque<>(List.of(identifiers).stream().map(UUID::fromString).toList());
        return new MessageFactory(Clock.fixed(NOW, ZoneOffset.UTC), values::removeFirst);
    }
}
