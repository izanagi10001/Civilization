package protocol.transport;

import java.io.IOException;
import java.util.Objects;

public final class DatagramPayloadException extends IOException {
    private final DatagramErrorCode code;

    public DatagramPayloadException(DatagramErrorCode code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
    }

    public DatagramPayloadException(DatagramErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code");
    }

    public DatagramErrorCode code() {
        return code;
    }
}
