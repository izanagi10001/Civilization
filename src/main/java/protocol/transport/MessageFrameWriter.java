package protocol.transport;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class MessageFrameWriter {
    private final DataOutputStream output;
    private final int maximumFrameBytes;

    public MessageFrameWriter(OutputStream output, int maximumFrameBytes) {
        this.output = new DataOutputStream(Objects.requireNonNull(output, "output"));
        if (maximumFrameBytes < 1) throw new IllegalArgumentException("maximumFrameBytes must be positive");
        this.maximumFrameBytes = maximumFrameBytes;
    }

    public synchronized void write(String message) throws IOException {
        byte[] payload = Objects.requireNonNull(message, "message").getBytes(StandardCharsets.UTF_8);
        if (payload.length < 1) {
            throw new FrameException(FrameErrorCode.INVALID_LENGTH, "Frame payload cannot be empty");
        }
        if (payload.length > maximumFrameBytes) {
            throw new FrameException(FrameErrorCode.FRAME_TOO_LARGE,
                    "Frame length " + payload.length + " exceeds limit " + maximumFrameBytes);
        }
        output.writeInt(payload.length);
        output.write(payload);
        output.flush();
    }
}
