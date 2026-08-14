package model.tribe.mission;

import model.resources.ResourceType;

import java.util.Map;

public enum MissionType {
    FOOD_STORAGE_SUPPORT(
            "Food Storage Support",
            "Deliver 20 Wood and 10 Stone to the tribe.",
            5,
            15,
            Map.of(ResourceType.WOOD, 20, ResourceType.STONE, 10),
            Map.of(ResourceType.FOOD, 30),
            1
    ),
    TRADE_ROUTE_CONNECTION(
            "Trade Route Connection",
            "Build a continuous road from a player building to a hex beside the camp.",
            10,
            0,
            Map.of(),
            Map.of(),
            1
    ),
    MILITARY_AID(
            "Military Aid",
            "Defeat 2 hostile units within 5 hexes of the camp.",
            8,
            20,
            Map.of(),
            Map.of(),
            2
    ),
    MINING_TOOLS(
            "Mining Tools",
            "Deliver 15 Wood and 10 Iron to the tribe.",
            6,
            15,
            Map.of(ResourceType.WOOD, 15, ResourceType.IRON, 10),
            Map.of(ResourceType.STONE, 20),
            1
    ),
    COASTAL_DEVELOPMENT(
            "Coastal Development",
            "Build a Dock no farther than 4 hexes from the camp.",
            10,
            0,
            Map.of(),
            Map.of(ResourceType.FOOD, 30),
            1
    );

    private final String title;
    private final String description;
    private final int durationTurns;
    private final int relationReward;
    private final Map<ResourceType, Integer> deliveryCost;
    private final Map<ResourceType, Integer> resourceReward;
    private final int requiredProgress;

    MissionType(String title, String description, int durationTurns, int relationReward,
                Map<ResourceType, Integer> deliveryCost, Map<ResourceType, Integer> resourceReward,
                int requiredProgress) {
        this.title = title;
        this.description = description;
        this.durationTurns = durationTurns;
        this.relationReward = relationReward;
        this.deliveryCost = Map.copyOf(deliveryCost);
        this.resourceReward = Map.copyOf(resourceReward);
        this.requiredProgress = requiredProgress;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getDurationTurns() { return durationTurns; }
    public int getRelationReward() { return relationReward; }
    public Map<ResourceType, Integer> getDeliveryCost() { return deliveryCost; }
    public Map<ResourceType, Integer> getResourceReward() { return resourceReward; }
    public int getRequiredProgress() { return requiredProgress; }
}
