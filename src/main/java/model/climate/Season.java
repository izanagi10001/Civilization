package model.climate;

import model.map.TerrainType;

import java.io.Serializable;

public enum Season implements Serializable {
    SPRING("Spring"),
    SUMMER("Summer"),
    AUTUMN("Autumn"),
    WINTER("Winter");

    public static final int LENGTH_IN_TURNS = 10;

    private final String displayName;

    Season(String displayName) {
        this.displayName = displayName;
    }

    public Season next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public int movementPenalty(TerrainType terrainType) {
        if (this == AUTUMN && terrainType == TerrainType.SEA) return 1;
        if (this == WINTER && terrainType.isBuildableLand()) return 1;
        return 0;
    }

    public String getDisplayName() {
        return displayName;
    }
}
