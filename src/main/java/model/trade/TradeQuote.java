package model.trade;

import model.resources.ResourceType;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record TradeQuote(ResourceType offeredResource, ResourceType requestedResource,
                         int offeredAmount, int receivedAmount, int baseRatePercent,
                         int effectiveRatePercent) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public TradeQuote {
        Objects.requireNonNull(offeredResource, "offeredResource");
        Objects.requireNonNull(requestedResource, "requestedResource");
        if (offeredAmount <= 0 || receivedAmount <= 0 || baseRatePercent <= 0
                || effectiveRatePercent < baseRatePercent || effectiveRatePercent > 100) {
            throw new IllegalArgumentException("Invalid trade quote");
        }
    }
}
