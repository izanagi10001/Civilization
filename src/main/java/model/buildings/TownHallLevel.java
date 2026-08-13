package model.buildings;

import model.resources.ResourceType;

import java.util.Map;
import java.util.Optional;

public enum TownHallLevel {
    BASE_CAMP(1, "Base Camp", 0, Map.of(), 0, 0, 0, 5),
    SETTLEMENT(2, "Settlement", 3,
            Map.of(ResourceType.WOOD, 50, ResourceType.STONE, 50), 100, 5, 50, 10),
    CAPITAL(3, "Capital", 5,
            Map.of(ResourceType.STONE, 100, ResourceType.IRON, 50), 150, 5, 0, 15);

    private final int number;
    private final String displayName;
    private final int requiredTurns;
    private final Map<ResourceType, Integer> upgradeCost;
    private final int storageCapacityBonus;
    private final int unitCapacityBonus;
    private final int completionHealing;
    private final int militaryUnitCap;

    TownHallLevel(int number, String displayName, int requiredTurns, Map<ResourceType, Integer> upgradeCost,
                  int storageCapacityBonus, int unitCapacityBonus, int completionHealing, int militaryUnitCap) {
        this.number = number;
        this.displayName = displayName;
        this.requiredTurns = requiredTurns;
        this.upgradeCost = Map.copyOf(upgradeCost);
        this.storageCapacityBonus = storageCapacityBonus;
        this.unitCapacityBonus = unitCapacityBonus;
        this.completionHealing = completionHealing;
        this.militaryUnitCap = militaryUnitCap;
    }

    public boolean meets(TownHallLevel requiredLevel) {
        return number >= requiredLevel.number;
    }

    public Optional<TownHallLevel> next() {
        return switch (this) {
            case BASE_CAMP -> Optional.of(SETTLEMENT);
            case SETTLEMENT -> Optional.of(CAPITAL);
            case CAPITAL -> Optional.empty();
        };
    }

    public int getNumber() {
        return number;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getRequiredTurns() {
        return requiredTurns;
    }

    public Map<ResourceType, Integer> getUpgradeCost() {
        return upgradeCost;
    }

    public int getStorageCapacityBonus() {
        return storageCapacityBonus;
    }

    public int getUnitCapacityBonus() {
        return unitCapacityBonus;
    }

    public int getCompletionHealing() {
        return completionHealing;
    }

    public int getMilitaryUnitCap() {
        return militaryUnitCap;
    }
}
