package protocol.transport;

import java.io.IOException;
import java.util.Objects;

public final class FrameException extends IOException {
    private final FrameErrorCode code;

    public FrameException(FrameErrorCode code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
    }

    public FrameException(FrameErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code");
    }

    public FrameErrorCode code() {
        return code;
    }
}
