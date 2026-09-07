package model.buildings;

import model.entity.OwnerId;
import model.item.ApothecaryProductionQueue;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.resources.ResourceType;
import model.resources.Treasury;

import java.io.Serial;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

public final class Apothecary extends Building {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final Map<ResourceType, Integer> CONSTRUCTION_COST = Map.of(
            ResourceType.WOOD, 30,
            ResourceType.STONE, 20
    );

    private final ApothecaryProductionQueue productionQueue = new ApothecaryProductionQueue();

    public Apothecary(OwnerId ownerId) {
        super(ownerId, 0, 1, null, 0, null, 120, 4);
    }

    public boolean queueItem(ConsumableItemType type, Treasury treasury, Instant createdAt) {
        return isActive() && productionQueue.submit(type, treasury, createdAt);
    }

    public Optional<ConsumableItem> progressProduction(Instant completedAt) {
        return isActive() ? productionQueue.progress(completedAt) : Optional.empty();
    }

    public ApothecaryProductionQueue getProductionQueue() {
        return productionQueue;
    }
}
