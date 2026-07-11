package model.map;

import model.*;
import model.buildings.Building;
import model.buildings.Improvement;
import model.units.Unit;

public class Hex {

    private int row;
    private int col;
    private double resourceCapacity;
    private TerrainType terrainType;
    private boolean isDiscovered;
    private ResourceType resourceType;
    private Unit unit;
    private Building building;
    private Improvement improvement;

    public Hex(int row, int col, double resourceCapacity, TerrainType terrainType, ResourceType resourceType) {
        this.row = row;
        this.col = col;
        this.resourceCapacity = resourceCapacity;
        this.terrainType = terrainType;
        this.resourceType = resourceType;

        this.building = null;
        this.unit = null;
        this.isDiscovered = false;
    }

    public int getRow() {
        return row;
    }


    public int getCol() {
        return col;
    }

    public void setCol(int col) {
        this.col = col;
    }

    public double getResourceCapacity() {
        return resourceCapacity;
    }



    public TerrainType getTerrainType() {
        return terrainType;
    }



    public boolean isDiscovered() {
        return isDiscovered;
    }

    public void setDiscovered(boolean discovered) {
        isDiscovered = discovered;
    }

    public Unit getUnit() {
        return unit;
    }

    public void setUnit(Unit unit) {
        this.unit = unit;
    }

    public Building getBuilding() {
        return building;
    }

    public void setBuilding(Building building) {
        this.building = building;
    }

    public void decreaseResource(double amount) {
        this.resourceCapacity -= amount;
        if (resourceCapacity < 0 ) {
            this.resourceCapacity = 0;
        }
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public Improvement getImprovement() {
        return improvement;
    }

    public void setImprovement(Improvement improvement) {
        this.improvement = improvement;
    }

    public void setTerrainType(TerrainType terrainType) {
        this.terrainType = terrainType;
    }

    public void setResourceType(ResourceType resourceType) {
        this.resourceType = resourceType;
    }

    public void setResourceCapacity(double resourceCapacity) {
        this.resourceCapacity = resourceCapacity;
    }
}
