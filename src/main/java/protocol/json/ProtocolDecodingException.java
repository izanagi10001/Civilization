package protocol.json;

import java.util.Objects;

public final class ProtocolDecodingException extends Exception {
    private final ProtocolErrorCode code;

    public ProtocolDecodingException(ProtocolErrorCode code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
    }

    public ProtocolDecodingException(ProtocolErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code");
    }

    public ProtocolErrorCode code() {
        return code;
    }
}
