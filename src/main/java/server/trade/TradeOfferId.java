package server.trade;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public record TradeOfferId(UUID value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public TradeOfferId {
        Objects.requireNonNull(value, "value");
    }

    public static TradeOfferId create() {
        return new TradeOfferId(UUID.randomUUID());
    }

    public static TradeOfferId parse(String value) {
        return new TradeOfferId(UUID.fromString(Objects.requireNonNull(value, "value")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
