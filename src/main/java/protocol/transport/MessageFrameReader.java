package protocol.transport;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

public final class MessageFrameReader {
    private final InputStream input;
    private final int maximumFrameBytes;

    public MessageFrameReader(InputStream input, int maximumFrameBytes) {
        this.input = Objects.requireNonNull(input, "input");
        if (maximumFrameBytes < 1) throw new IllegalArgumentException("maximumFrameBytes must be positive");
        this.maximumFrameBytes = maximumFrameBytes;
    }

    public Optional<String> read() throws IOException {
        int first = input.read();
        if (first < 0) return Optional.empty();
        int second = readHeaderByte();
        int third = readHeaderByte();
        int fourth = readHeaderByte();
        int length = (first << 24) | (second << 16) | (third << 8) | fourth;
        if (length < 1) {
            throw new FrameException(FrameErrorCode.INVALID_LENGTH, "Frame length must be positive");
        }
        if (length > maximumFrameBytes) {
            throw new FrameException(FrameErrorCode.FRAME_TOO_LARGE,
                    "Frame length " + length + " exceeds limit " + maximumFrameBytes);
        }
        byte[] payload = input.readNBytes(length);
        if (payload.length != length) {
            throw new FrameException(FrameErrorCode.TRUNCATED_PAYLOAD,
                    "Expected " + length + " payload bytes but received " + payload.length);
        }
        return Optional.of(decode(payload));
    }

    private int readHeaderByte() throws IOException {
        int value = input.read();
        if (value < 0) {
            throw new FrameException(FrameErrorCode.TRUNCATED_HEADER,
                    "Connection ended before the frame header was complete");
        }
        return value;
    }

    private String decode(byte[] payload) throws FrameException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(payload))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new FrameException(FrameErrorCode.MALFORMED_UTF8,
                    "Frame payload is not valid UTF-8", exception);
        }
    }
}
