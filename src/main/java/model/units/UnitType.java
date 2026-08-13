package model.units;

import model.entity.OwnerId;
import model.buildings.TownHallLevel;
import model.map.Hex;
import model.resources.ResourceType;

import java.util.Map;

public enum UnitType {
    WORKER("Worker", 2, TownHallLevel.BASE_CAMP, Map.of(ResourceType.FOOD, 10)),
    BUILDER("Builder", 3, TownHallLevel.BASE_CAMP, Map.of(ResourceType.WOOD, 15)),
    EXPLORER("Explorer", 4, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.FOOD, 10, ResourceType.WOOD, 5)),
    BORDER_EXPANDER("Border Expander", 5, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.FOOD, 15, ResourceType.WOOD, 20));

    private final String displayName;
    private final int requiredTurns;
    private final TownHallLevel requiredTownHallLevel;
    private final Map<ResourceType, Integer> cost;

    UnitType(String displayName, int requiredTurns, TownHallLevel requiredTownHallLevel,
             Map<ResourceType, Integer> cost) {
        this.displayName = displayName;
        this.requiredTurns = requiredTurns;
        this.requiredTownHallLevel = requiredTownHallLevel;
        this.cost = Map.copyOf(cost);
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getRequiredTurns() {
        return requiredTurns;
    }

    public TownHallLevel getRequiredTownHallLevel() {
        return requiredTownHallLevel;
    }

    public Map<ResourceType, Integer> getCost() {
        return cost;
    }

    public Unit create(OwnerId ownerId, Hex startHex) {
        return switch (this) {
            case WORKER -> new Worker(ownerId, startHex);
            case BUILDER -> new Builder(ownerId, startHex);
            case EXPLORER -> new Explorer(ownerId, startHex);
            case BORDER_EXPANDER -> new BorderExpander(ownerId, startHex);
        };
    }
}
