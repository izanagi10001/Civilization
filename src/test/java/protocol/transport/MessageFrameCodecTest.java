package protocol.transport;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageFrameCodecTest {
    @Test
    void unicodeMessageRoundTripsWithBigEndianLengthPrefix() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        MessageFrameWriter writer = new MessageFrameWriter(bytes, 1_024);

        writer.write("{\"message\":\"سلام دنیا\"}");

        byte[] frame = bytes.toByteArray();
        int declaredLength = ByteBuffer.wrap(frame, 0, Integer.BYTES).getInt();
        assertEquals(frame.length - Integer.BYTES, declaredLength);
        assertEquals("{\"message\":\"سلام دنیا\"}",
                new MessageFrameReader(new ByteArrayInputStream(frame), 1_024).read().orElseThrow());
    }

    @Test
    void cleanEndOfStreamIsDifferentFromTruncatedData() throws Exception {
        assertTrue(new MessageFrameReader(new ByteArrayInputStream(new byte[0]), 16).read().isEmpty());

        FrameException header = assertThrows(FrameException.class,
                () -> new MessageFrameReader(new ByteArrayInputStream(new byte[]{0, 0}), 16).read());
        FrameException payload = assertThrows(FrameException.class,
                () -> new MessageFrameReader(new ByteArrayInputStream(new byte[]{0, 0, 0, 3, 1, 2}), 16).read());

        assertEquals(FrameErrorCode.TRUNCATED_HEADER, header.code());
        assertEquals(FrameErrorCode.TRUNCATED_PAYLOAD, payload.code());
    }

    @Test
    void invalidAndOversizedLengthsAreRejectedBeforeAllocation() {
        byte[] zeroLength = ByteBuffer.allocate(4).putInt(0).array();
        byte[] oversized = ByteBuffer.allocate(4).putInt(17).array();

        FrameException invalid = assertThrows(FrameException.class,
                () -> new MessageFrameReader(new ByteArrayInputStream(zeroLength), 16).read());
        FrameException tooLarge = assertThrows(FrameException.class,
                () -> new MessageFrameReader(new ByteArrayInputStream(oversized), 16).read());
        FrameException writeTooLarge = assertThrows(FrameException.class,
                () -> new MessageFrameWriter(new ByteArrayOutputStream(), 4).write("12345"));

        assertEquals(FrameErrorCode.INVALID_LENGTH, invalid.code());
        assertEquals(FrameErrorCode.FRAME_TOO_LARGE, tooLarge.code());
        assertEquals(FrameErrorCode.FRAME_TOO_LARGE, writeTooLarge.code());
    }

    @Test
    void malformedUtf8IsRejectedInsteadOfBeingSilentlyReplaced() {
        byte[] invalidUtf8 = new byte[]{0, 0, 0, 2, (byte) 0xC3, 0x28};

        FrameException exception = assertThrows(FrameException.class,
                () -> new MessageFrameReader(new ByteArrayInputStream(invalidUtf8), 16).read());

        assertEquals(FrameErrorCode.MALFORMED_UTF8, exception.code());
        assertArrayEquals(new byte[]{(byte) 0xC3, 0x28},
                java.util.Arrays.copyOfRange(invalidUtf8, 4, invalidUtf8.length));
    }
}
