package protocol.message;

import java.util.Map;

public record StateUpdateBroadcast(long revision, String reason, Map<String, String> visibleState)
        implements ProtocolMessage {
    public StateUpdateBroadcast {
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        reason = MessageFields.requireToken(reason, "reason");
        visibleState = MessageFields.immutableMap(visibleState, "visibleState");
    }
}
