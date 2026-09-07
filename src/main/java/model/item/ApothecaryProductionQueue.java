package model.item;

import model.resources.Treasury;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class ApothecaryProductionQueue implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private ItemProductionOrder activeOrder;

    public synchronized boolean submit(
            ConsumableItemType itemType,
            Treasury treasury,
            Instant createdAt
    ) {
        ConsumableItemType type = Objects.requireNonNull(itemType, "itemType");
        Objects.requireNonNull(treasury, "treasury");
        Objects.requireNonNull(createdAt, "createdAt");
        if (activeOrder != null || !treasury.spend(type.getCost())) return false;
        activeOrder = new ItemProductionOrder(type, createdAt);
        return true;
    }

    public synchronized Optional<ConsumableItem> progress(Instant completedAt) {
        Objects.requireNonNull(completedAt, "completedAt");
        if (activeOrder == null || !activeOrder.progressTurn()) return Optional.empty();
        ConsumableItem completed = ConsumableItem.create(activeOrder.getItemType(), completedAt);
        activeOrder = null;
        return Optional.of(completed);
    }

    public synchronized boolean canAcceptOrder() {
        return activeOrder == null;
    }

    public synchronized Optional<ItemProductionOrder> activeOrder() {
        return Optional.ofNullable(activeOrder);
    }
}
