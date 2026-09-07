package client.network;

import java.util.Objects;

public record UdpClientFailure(UdpClientFailureCode code, String detail) {
    public UdpClientFailure {
        Objects.requireNonNull(code, "code");
        detail = Objects.requireNonNullElse(detail, "").trim();
        if (detail.isEmpty()) throw new IllegalArgumentException("detail cannot be blank");
    }
}
