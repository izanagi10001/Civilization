package protocol.transport;

import org.junit.jupiter.api.Test;
import protocol.json.MessageCodec;
import protocol.message.ActionRequest;
import protocol.message.CursorUpdateSignal;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import protocol.message.PingRequest;
import protocol.message.RealtimeMessageFactory;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealtimeDatagramCodecTest {
    private final RealtimeDatagramCodec codec = new RealtimeDatagramCodec(1_200);

    @Test
    void realtimeMessagesRoundTripAsBoundedUtf8Json() throws Exception {
        RealtimeMessageFactory messages = new RealtimeMessageFactory();
        MessageEnvelope<PingRequest> ping = messages.ping(17);
        MessageEnvelope<CursorUpdateSignal> cursor = messages.cursorUpdate(18, 0.25, 0.75);

        byte[] pingBytes = codec.encode(ping);
        byte[] cursorBytes = codec.encode(cursor);

        assertEquals(ping, codec.decode(pingBytes, pingBytes.length));
        assertEquals(cursor, codec.decode(cursorBytes, cursorBytes.length));
        assertTrue(new String(cursorBytes, StandardCharsets.UTF_8).startsWith("{"));
    }

    @Test
    void stateChangingTcpMessagesCannotEnterTheUdpCodec() {
        MessageEnvelope<ActionRequest> action = new MessageFactory().actionRequest(
                new ActionRequest("END_TURN", Map.of()));
        byte[] encoded = new MessageCodec().encode(action).getBytes(StandardCharsets.UTF_8);

        DatagramPayloadException exception = assertThrows(DatagramPayloadException.class,
                () -> codec.decode(encoded, encoded.length));

        assertEquals(DatagramErrorCode.NON_REALTIME_PAYLOAD, exception.code());
    }

    @Test
    void invalidUtf8AndOversizedPayloadsAreRejectedBeforeJsonParsing() {
        DatagramPayloadException malformed = assertThrows(DatagramPayloadException.class,
                () -> codec.decode(new byte[]{(byte) 0xC3, 0x28}, 2));
        DatagramPayloadException oversized = assertThrows(DatagramPayloadException.class,
                () -> codec.decode(new byte[1_201], 1_201));

        assertEquals(DatagramErrorCode.MALFORMED_UTF8, malformed.code());
        assertEquals(DatagramErrorCode.PAYLOAD_TOO_LARGE, oversized.code());
    }
}
