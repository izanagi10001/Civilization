package protocol.message;

import java.util.Map;

public record ActionResponse(String action, String resultCode, Map<String, String> result)
        implements ProtocolMessage {
    public ActionResponse {
        action = MessageFields.requireToken(action, "action");
        resultCode = MessageFields.requireToken(resultCode, "resultCode");
        result = MessageFields.immutableMap(result, "result");
    }
}
