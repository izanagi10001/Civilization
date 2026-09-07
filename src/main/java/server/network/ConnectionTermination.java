package server.network;

import java.util.Objects;

public record ConnectionTermination(ConnectionCloseReason reason, String detail) {
    public ConnectionTermination {
        Objects.requireNonNull(reason, "reason");
        detail = Objects.requireNonNullElse(detail, "");
    }
}
