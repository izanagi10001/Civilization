package protocol.message;

import java.util.Map;

public record StateUpdateBroadcast(long revision, String reason, Map<String, String> visibleState)
        implements ProtocolMessage {
    private static final int MAXIMUM_VISIBLE_STATE_ENTRIES = 20_000;

    public StateUpdateBroadcast {
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        reason = MessageFields.requireToken(reason, "reason");
        visibleState = MessageFields.immutableMap(
                visibleState, "visibleState", MAXIMUM_VISIBLE_STATE_ENTRIES);
    }
}
