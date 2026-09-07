package model.item;

import model.resources.ResourceType;

import java.util.Map;

public enum ConsumableItemType {
    TELEPORT("Teleport", Map.of(ResourceType.FOOD, 20, ResourceType.IRON, 15)),
    MOVEMENT("Movement", Map.of(ResourceType.FOOD, 15, ResourceType.WOOD, 10)),
    COMBAT("Combat", Map.of(ResourceType.STONE, 10, ResourceType.IRON, 10));

    private final String displayName;
    private final Map<ResourceType, Integer> cost;

    ConsumableItemType(String displayName, Map<ResourceType, Integer> cost) {
        this.displayName = displayName;
        this.cost = Map.copyOf(cost);
    }

    public String getDisplayName() {
        return displayName;
    }

    public Map<ResourceType, Integer> getCost() {
        return cost;
    }
}
