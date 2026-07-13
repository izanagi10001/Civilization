package model.resources;

import java.util.HashMap;
import java.util.Map;

public class Treasury {

    private Map<ResourceType, Inventory> inventories;

    public Treasury(int defaultCapacity) {
        this.inventories = new HashMap<>();
        inventories.put(ResourceType.FOOD, new FoodInventory(defaultCapacity));
        inventories.put(ResourceType.WOOD, new WoodInventory(defaultCapacity));
        inventories.put(ResourceType.STONE, new StoneInventory(defaultCapacity));
        inventories.put(ResourceType.IRON, new IronInventory(defaultCapacity));
    }

    public void addResource(ResourceType type, int amount) {
        inventories.get(type).add(amount);
    }

    public boolean consumeResource(ResourceType type, int amount) {
        return inventories.get(type).consume(amount);
    }

    public Inventory getInventory(ResourceType type) {
        return inventories.get(type);
    }

    public void upgradeAllCapacities(int extraCapacity) {
        for (Inventory inventory : inventories.values()) {
            inventory.setMaxCapacity(inventory.getMaxCapacity() + extraCapacity);
        }
    }
}