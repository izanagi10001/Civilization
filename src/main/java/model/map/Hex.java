package model.map;

import model.buildings.Building;
import model.resources.ResourceType;
import model.units.Unit;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public final class Hex implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final int row;
    private final int col;
    private double resourceCapacity;
    private TerrainType terrainType;
    private boolean discovered;
    private boolean insideBorder;
    private ResourceType resourceType;
    private Unit unit;
    private Building building;

    public Hex(int row, int col, double resourceCapacity, TerrainType terrainType, ResourceType resourceType) {
        if (row < 0 || col < 0 || resourceCapacity < 0) {
            throw new IllegalArgumentException("Invalid hex values");
        }
        this.row = row;
        this.col = col;
        this.resourceCapacity = resourceCapacity;
        this.terrainType = Objects.requireNonNull(terrainType, "terrainType");
        this.resourceType = resourceType;
    }

    public void decreaseResource(double amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        resourceCapacity = Math.max(0, resourceCapacity - amount);
    }

    public void setResourceCapacity(double resourceCapacity) {
        if (resourceCapacity < 0) throw new IllegalArgumentException("resourceCapacity");
        this.resourceCapacity = resourceCapacity;
    }

    public void setTerrainType(TerrainType terrainType) {
        this.terrainType = Objects.requireNonNull(terrainType, "terrainType");
    }

    public int getRow() { return row; }
    public int getCol() { return col; }
    public double getResourceCapacity() { return resourceCapacity; }
    public TerrainType getTerrainType() { return terrainType; }
    public boolean isDiscovered() { return discovered; }
    public void setDiscovered(boolean discovered) { this.discovered = discovered; }
    public boolean isInsideBorder() { return insideBorder; }
    public void setInsideBorder(boolean insideBorder) { this.insideBorder = insideBorder; }
    public ResourceType getResourceType() { return resourceType; }
    public void setResourceType(ResourceType resourceType) { this.resourceType = resourceType; }
    public Unit getUnit() { return unit; }
    public void setUnit(Unit unit) { this.unit = unit; }
    public Building getBuilding() { return building; }
    public void setBuilding(Building building) { this.building = building; }
}
