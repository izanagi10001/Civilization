package client.network;

import java.util.Objects;

public record ClientNetworkFailure(ClientFailureCode code, String detail) {
    public ClientNetworkFailure {
        Objects.requireNonNull(code, "code");
        detail = Objects.requireNonNullElse(detail, "").trim();
        if (detail.isEmpty()) throw new IllegalArgumentException("detail cannot be blank");
    }
}
