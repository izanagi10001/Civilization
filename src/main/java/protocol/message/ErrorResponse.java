package protocol.message;

import java.util.Map;

public record ErrorResponse(String code, String message, boolean retryable, Map<String, String> details)
        implements ProtocolMessage {
    public ErrorResponse {
        code = MessageFields.requireToken(code, "code");
        message = MessageFields.requireText(message, "message");
        details = MessageFields.immutableMap(details, "details");
    }
}
