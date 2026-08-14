package view.ui;

import model.buildings.BuildingType;

import java.util.Objects;

public record UnitActionCommand(Type type, BuildingType buildingType) {
    public enum Type {
        BUILD,
        STATION_WORKER,
        RELEASE_WORKER,
        EXPAND_BORDER,
        ATTACK,
        BUILD_ROAD,
        BUILD_WALL,
        DEMOLISH_BUILDING,
        DEMOLISH_ROAD,
        DEMOLISH_WALL
    }

    public UnitActionCommand {
        Objects.requireNonNull(type, "type");
        if (type == Type.BUILD && buildingType == null) {
            throw new IllegalArgumentException("A build command requires a building type");
        }
    }

    public static UnitActionCommand build(BuildingType type) {
        return new UnitActionCommand(Type.BUILD, type);
    }

    public static UnitActionCommand of(Type type) {
        return new UnitActionCommand(type, null);
    }
}
