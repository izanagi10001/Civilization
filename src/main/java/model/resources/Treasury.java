package model.resources;

import java.io.Serial;
import java.io.Serializable;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class Treasury implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Map<ResourceType, Inventory> inventories = new EnumMap<>(ResourceType.class);

    public Treasury(int defaultCapacity) {
        if (defaultCapacity < 0) throw new IllegalArgumentException("defaultCapacity");
        inventories.put(ResourceType.FOOD, new Inventory(ResourceType.FOOD, defaultCapacity));
        inventories.put(ResourceType.WOOD, new Inventory(ResourceType.WOOD, defaultCapacity));
        inventories.put(ResourceType.STONE, new Inventory(ResourceType.STONE, defaultCapacity));
        inventories.put(ResourceType.IRON, new Inventory(ResourceType.IRON, defaultCapacity));
    }

    public void addResource(ResourceType type, int amount) {
        inventoryFor(type).add(amount);
    }

    public boolean consumeResource(ResourceType type, int amount) {
        return inventoryFor(type).consume(amount);
    }

    public boolean canAfford(Map<ResourceType, Integer> cost) {
        if (cost == null) return false;
        return cost.entrySet().stream().allMatch(entry ->
                entry.getValue() != null
                        && entry.getValue() >= 0
                        && getAmount(entry.getKey()) >= entry.getValue());
    }

    public boolean spend(Map<ResourceType, Integer> cost) {
        if (!canAfford(cost)) return false;
        cost.forEach(this::consumeResource);
        return true;
    }

    public void refund(Map<ResourceType, Integer> cost) {
        Objects.requireNonNull(cost, "cost").forEach(this::addResource);
    }

    public void upgradeAllCapacities(int extraCapacity) {
        if (extraCapacity < 0) throw new IllegalArgumentException("extraCapacity");
        for (Inventory inventory : inventories.values()) {
            inventory.setMaxCapacity(inventory.getMaxCapacity() + extraCapacity);
        }
    }

    public Inventory getInventory(ResourceType type) { return inventoryFor(type); }
    public int getAmount(ResourceType type) { return inventoryFor(type).getAmount(); }

    private Inventory inventoryFor(ResourceType type) {
        Inventory inventory = inventories.get(Objects.requireNonNull(type, "type"));
        if (inventory == null) throw new IllegalArgumentException("Unsupported treasury resource: " + type);
        return inventory;
    }
}
