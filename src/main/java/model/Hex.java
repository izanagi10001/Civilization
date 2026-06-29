package model;

public class Hex {

    private int row;
    private int col;
    private int resourceCapacity;
    private TerrainType terrainType;
    private boolean isDiscovered;
    private ResourceType resourceType;
    private Unit unit;
    private Building building;

    public Hex(int row, int col, int resourceCapacity, TerrainType terrainType) {
        this.row = row;
        this.col = col;
        this.resourceCapacity = resourceCapacity;
        this.terrainType = terrainType;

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

    public int getResourceCapacity() {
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

    public void decreaseResource(int amount) {
        this.resourceCapacity -= amount;
    }

    public ResourceType getResourceType() {
        return resourceType;
    }
}
