package protocol.transport;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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

    @Test
    void concurrentWritersNeverInterleaveFrameBytes() throws Exception {
        int workerCount = 8;
        int messagesPerWorker = 100;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        MessageFrameWriter writer = new MessageFrameWriter(bytes, 1_024);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(workerCount);
        Set<String> expected = new HashSet<>();
        try {
            List<Future<?>> tasks = new java.util.ArrayList<>();
            for (int worker = 0; worker < workerCount; worker++) {
                int workerId = worker;
                for (int message = 0; message < messagesPerWorker; message++) {
                    expected.add("worker-" + worker + "-message-" + message);
                }
                tasks.add(workers.submit(() -> {
                    assertTrue(start.await(2, TimeUnit.SECONDS));
                    for (int message = 0; message < messagesPerWorker; message++) {
                        writer.write("worker-" + workerId + "-message-" + message);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> task : tasks) task.get(5, TimeUnit.SECONDS);
        } finally {
            workers.shutdownNow();
        }

        MessageFrameReader reader = new MessageFrameReader(
                new ByteArrayInputStream(bytes.toByteArray()), 1_024);
        Set<String> actual = new HashSet<>();
        Optional<String> next;
        while ((next = reader.read()).isPresent()) actual.add(next.orElseThrow());

        assertEquals(expected, actual);
        assertEquals(workerCount * messagesPerWorker, actual.size());
    }
}
