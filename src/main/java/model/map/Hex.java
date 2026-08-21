package model.map;

import model.buildings.Building;
import model.entity.EntityId;
import model.resources.ResourceType;
import model.units.Unit;
import model.units.UnitStack;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class Hex implements Serializable {
    @Serial
    private static final long serialVersionUID = 3L;

    private final int row;
    private final int col;
    private double resourceCapacity;
    private TerrainType terrainType;
    private boolean discovered;
    private boolean insideBorder;
    private ResourceType resourceType;
    private final UnitStack unitStack;
    private Building building;
    private Road road;

    public Hex(int row, int col, double resourceCapacity, TerrainType terrainType, ResourceType resourceType) {
        if (row < 0 || col < 0 || resourceCapacity < 0) {
            throw new IllegalArgumentException("Invalid hex values");
        }
        this.row = row;
        this.col = col;
        this.resourceCapacity = resourceCapacity;
        this.terrainType = Objects.requireNonNull(terrainType, "terrainType");
        this.resourceType = resourceType;
        this.unitStack = new UnitStack();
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
    public boolean canAcceptUnit(Unit unit) { return unitStack.canAdd(unit); }
    public boolean addUnit(Unit unit) { return unitStack.add(unit); }
    public boolean removeUnit(Unit unit) { return unitStack.remove(unit); }
    public boolean containsUnit(Unit unit) { return unitStack.contains(unit); }
    public Optional<Unit> findUnit(EntityId unitId) { return unitStack.find(unitId); }
    public Optional<Unit> getFirstUnit() { return unitStack.first(); }
    public List<Unit> getUnits() { return unitStack.asList(); }
    public int getUnitCount() { return unitStack.size(); }
    public boolean hasUnits() { return !unitStack.isEmpty(); }
    public Building getBuilding() { return building; }
    public void setBuilding(Building building) { this.building = building; }
    public boolean hasRoad() { return road != null && road.isActive(); }
    public Optional<Road> getRoad() { return Optional.ofNullable(road); }

    boolean attachRoad(Road candidate) {
        if (road != null || candidate == null || !candidate.canPlaceOn(this)) return false;
        road = candidate;
        return true;
    }

    boolean detachRoad(Road candidate) {
        if (road != candidate) return false;
        road = null;
        return true;
    }
}
