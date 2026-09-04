package client.state;

import protocol.message.StateUpdateBroadcast;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record ClientState(long revision, String reason, Map<String, String> visibleState) {
    public ClientState {
        if (revision < 0) throw new IllegalArgumentException("revision cannot be negative");
        reason = Objects.requireNonNull(reason, "reason").trim();
        if (reason.isEmpty()) throw new IllegalArgumentException("reason cannot be blank");
        visibleState = immutableCopy(visibleState);
    }

    public static ClientState from(StateUpdateBroadcast update) {
        StateUpdateBroadcast source = Objects.requireNonNull(update, "update");
        return new ClientState(source.revision(), source.reason(), source.visibleState());
    }

    private static Map<String, String> immutableCopy(Map<String, String> source) {
        Objects.requireNonNull(source, "visibleState");
        LinkedHashMap<String, String> copy = new LinkedHashMap<>();
        source.forEach((key, value) -> copy.put(
                Objects.requireNonNull(key, "visibleState key"),
                Objects.requireNonNull(value, "visibleState value")));
        return Collections.unmodifiableMap(copy);
    }
}
