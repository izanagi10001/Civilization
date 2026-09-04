package model.map;

public enum TerrainType {
    PLAINS("Plains", 1),
    FOREST("Forest", 2),
    MOUNTAIN("Mineable Mountain", 2),
    MOUNTAIN_RANGE("Mountain Range", 999),
    VOLCANO("Volcano", 999),
    GRASSLAND("Grassland", 1),
    COAST("Coast", 1),
    SEA("Sea", 1);

    private final String displayName;
    private final int movementCost;

    TerrainType(String displayName, int movementCost) {
        this.displayName = displayName;
        this.movementCost = movementCost;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getMovementCost() {
        return movementCost;
    }

    public boolean isWater() {
        return this == SEA;
    }

    public boolean isImpassable() {
        return this == MOUNTAIN_RANGE || this == VOLCANO;
    }

    public boolean isBuildableLand() {
        return this != SEA && this != MOUNTAIN_RANGE && this != VOLCANO;
    }

    public String getTraversalDescription() {
        if (this == MOUNTAIN_RANGE) return "Impassable: no movement, resources or construction";
        if (this == VOLCANO) return "Impassable: active volcanic terrain";
        if (this == SEA) return "Requires Sailing";
        return "Movement cost: " + movementCost;
    }

}
