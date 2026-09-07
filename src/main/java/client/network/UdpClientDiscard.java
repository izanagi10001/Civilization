package client.network;

import java.util.Objects;

public record UdpClientDiscard(String reason, String detail) {
    public UdpClientDiscard {
        reason = Objects.requireNonNull(reason, "reason").trim();
        detail = Objects.requireNonNullElse(detail, "").trim();
        if (reason.isEmpty()) throw new IllegalArgumentException("reason cannot be blank");
        if (detail.isEmpty()) throw new IllegalArgumentException("detail cannot be blank");
    }
}
