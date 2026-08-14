package model.infrastructure;

import model.resources.ResourceType;

import java.util.Map;

public enum InfrastructureType {
    ROAD("Road", Map.of(ResourceType.WOOD, 5, ResourceType.STONE, 2)),
    WALL("Wall", Map.of(ResourceType.WOOD, 5, ResourceType.STONE, 15));

    private final String displayName;
    private final Map<ResourceType, Integer> cost;

    InfrastructureType(String displayName, Map<ResourceType, Integer> cost) {
        this.displayName = displayName;
        this.cost = Map.copyOf(cost);
    }

    public String getDisplayName() { return displayName; }
    public Map<ResourceType, Integer> getCost() { return cost; }
}
