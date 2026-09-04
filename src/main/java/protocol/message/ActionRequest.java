package protocol.message;

import java.util.Map;

public record ActionRequest(String action, Map<String, String> arguments) implements ProtocolMessage {
    public ActionRequest {
        action = MessageFields.requireToken(action, "action");
        arguments = MessageFields.immutableMap(arguments, "arguments");
    }
}
