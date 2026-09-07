package server.trade;

import model.entity.OwnerId;
import model.resources.ResourceType;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record PlayerTradeOffer(
        TradeOfferId id,
        Instant createdAt,
        OwnerId requesterId,
        OwnerId recipientId,
        Map<ResourceType, Integer> offeredResources,
        Map<ResourceType, Integer> requestedResources
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final Set<ResourceType> TRADABLE_RESOURCES = Set.of(
            ResourceType.FOOD, ResourceType.WOOD, ResourceType.STONE, ResourceType.IRON);

    public PlayerTradeOffer {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(recipientId, "recipientId");
        if (requesterId.equals(recipientId)) {
            throw new IllegalArgumentException("a trade offer requires two distinct players");
        }
        offeredResources = immutableResources(offeredResources, "offeredResources");
        requestedResources = immutableResources(requestedResources, "requestedResources");
        if (offeredResources.keySet().stream().anyMatch(requestedResources::containsKey)) {
            throw new IllegalArgumentException("the same resource cannot be offered and requested");
        }
    }

    public boolean involves(OwnerId playerId) {
        return requesterId.equals(playerId) || recipientId.equals(playerId);
    }

    public boolean isBetween(OwnerId first, OwnerId second) {
        return requesterId.equals(first) && recipientId.equals(second)
                || requesterId.equals(second) && recipientId.equals(first);
    }

    private static Map<ResourceType, Integer> immutableResources(
            Map<ResourceType, Integer> source,
            String field
    ) {
        Map<ResourceType, Integer> values = Objects.requireNonNull(source, field);
        if (values.isEmpty()) throw new IllegalArgumentException(field + " cannot be empty");
        EnumMap<ResourceType, Integer> result = new EnumMap<>(ResourceType.class);
        values.forEach((type, amount) -> {
            if (!TRADABLE_RESOURCES.contains(type) || amount == null || amount <= 0) {
                throw new IllegalArgumentException(field + " contains an invalid resource amount");
            }
            result.put(type, amount);
        });
        return Map.copyOf(result);
    }
}
