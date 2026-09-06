package model.resources;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class Treasury implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Map<ResourceType, Inventory> inventories = new EnumMap<>(ResourceType.class);
    private EnumMap<ResourceType, Integer> reserved = new EnumMap<>(ResourceType.class);

    public Treasury(int defaultCapacity) {
        if (defaultCapacity < 0) throw new IllegalArgumentException("defaultCapacity");
        inventories.put(ResourceType.FOOD, new Inventory(ResourceType.FOOD, defaultCapacity));
        inventories.put(ResourceType.WOOD, new Inventory(ResourceType.WOOD, defaultCapacity));
        inventories.put(ResourceType.STONE, new Inventory(ResourceType.STONE, defaultCapacity));
        inventories.put(ResourceType.IRON, new Inventory(ResourceType.IRON, defaultCapacity));
    }

    public synchronized void addResource(ResourceType type, int amount) {
        inventoryFor(type).add(amount);
    }

    public synchronized boolean consumeResource(ResourceType type, int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        if (getAmount(type) < amount) return false;
        return inventoryFor(type).consume(amount);
    }

    public synchronized boolean canAfford(Map<ResourceType, Integer> cost) {
        if (cost == null) return false;
        return cost.entrySet().stream().allMatch(entry ->
                entry.getValue() != null
                        && entry.getValue() >= 0
                        && getAmount(entry.getKey()) >= entry.getValue());
    }

    public synchronized boolean spend(Map<ResourceType, Integer> cost) {
        if (!canAfford(cost)) return false;
        cost.forEach(this::consumeResource);
        return true;
    }

    public synchronized void refund(Map<ResourceType, Integer> cost) {
        Objects.requireNonNull(cost, "cost").forEach(this::addResource);
    }

    public synchronized boolean reserve(Map<ResourceType, Integer> resources) {
        if (!canAfford(resources)) return false;
        resources.forEach((type, amount) -> reserved.merge(type, amount, Math::addExact));
        return true;
    }

    public synchronized boolean releaseReservation(Map<ResourceType, Integer> resources) {
        if (!hasReservation(resources)) return false;
        resources.forEach((type, amount) -> reserved.compute(type, (ignored, existing) -> {
            int remainder = existing - amount;
            return remainder == 0 ? null : remainder;
        }));
        return true;
    }

    public synchronized boolean commitReservation(Map<ResourceType, Integer> resources) {
        if (!hasReservation(resources)) return false;
        for (Map.Entry<ResourceType, Integer> entry : resources.entrySet()) {
            if (!inventoryFor(entry.getKey()).consume(entry.getValue())) {
                throw new IllegalStateException("reserved treasury resources became unavailable");
            }
        }
        if (!releaseReservation(resources)) {
            throw new IllegalStateException("reserved treasury resources could not be released");
        }
        return true;
    }

    public synchronized boolean canStore(Map<ResourceType, Integer> resources) {
        if (resources == null) return false;
        return resources.entrySet().stream().allMatch(entry -> {
            Integer amount = entry.getValue();
            if (amount == null || amount < 0) return false;
            Inventory inventory = inventoryFor(entry.getKey());
            return (long) inventory.getAmount() + amount <= inventory.getMaxCapacity();
        });
    }

    public synchronized void upgradeAllCapacities(int extraCapacity) {
        if (extraCapacity < 0) throw new IllegalArgumentException("extraCapacity");
        for (Inventory inventory : inventories.values()) {
            inventory.setMaxCapacity(inventory.getMaxCapacity() + extraCapacity);
        }
    }

    public synchronized Inventory getInventory(ResourceType type) { return inventoryFor(type); }
    public synchronized int getAmount(ResourceType type) {
        return inventoryFor(type).getAmount() - getReservedAmount(type);
    }

    public synchronized int getReservedAmount(ResourceType type) {
        Objects.requireNonNull(type, "type");
        return reserved.getOrDefault(type, 0);
    }

    private boolean hasReservation(Map<ResourceType, Integer> resources) {
        if (resources == null) return false;
        return resources.entrySet().stream().allMatch(entry -> entry.getValue() != null
                && entry.getValue() >= 0
                && getReservedAmount(entry.getKey()) >= entry.getValue());
    }

    private Inventory inventoryFor(ResourceType type) {
        Inventory inventory = inventories.get(Objects.requireNonNull(type, "type"));
        if (inventory == null) throw new IllegalArgumentException("Unsupported treasury resource: " + type);
        return inventory;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (reserved == null) reserved = new EnumMap<>(ResourceType.class);
    }
}
