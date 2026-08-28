package model.economy;

import model.resources.Inventory;
import model.resources.ResourceType;
import model.resources.Treasury;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class TurnResourceLedger {
    private final Treasury treasury;
    private final Map<ResourceType, Long> overflow = new EnumMap<>(ResourceType.class);

    public TurnResourceLedger(Treasury treasury) {
        this.treasury = Objects.requireNonNull(treasury, "treasury");
    }

    public void credit(ResourceType type, int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        Inventory inventory = treasury.getInventory(type);
        int stored = Math.min(amount, inventory.getMaxCapacity() - inventory.getAmount());
        inventory.add(stored);
        overflow.merge(type, (long) amount - stored, Math::addExact);
    }

    public long available(ResourceType type) {
        return Math.addExact(treasury.getAmount(type), overflow.getOrDefault(type, 0L));
    }

    public boolean spend(ResourceType type, int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        if (available(type) < amount) return false;
        long pending = overflow.getOrDefault(type, 0L);
        int fromOverflow = (int) Math.min(amount, pending);
        overflow.put(type, pending - fromOverflow);
        return treasury.consumeResource(type, amount - fromOverflow);
    }

    public void settle() {
        overflow.forEach((type, amount) -> {
            Inventory inventory = treasury.getInventory(type);
            inventory.add((int) Math.min(amount, inventory.getMaxCapacity() - inventory.getAmount()));
        });
        overflow.clear();
    }
}
