package model.trade;

import model.resources.ResourceType;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record TradeOffer(ResourceType offeredResource, ResourceType requestedResource, int offeredAmount)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public TradeOffer {
        Objects.requireNonNull(offeredResource, "offeredResource");
        Objects.requireNonNull(requestedResource, "requestedResource");
    }
}
