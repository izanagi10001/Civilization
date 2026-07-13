package model.buildings;

import model.map.Hex;
import model.resources.ResourceType;
import model.units.Worker;

import java.util.ArrayList;
import java.util.List;

public abstract class Building {

    protected Hex currentHex;
    protected boolean isActive;
    protected int missedUpkeepTurns;
    protected List<Worker> stationedWorkers;

    protected final int workerCapacity;
    protected final int visionRadius;
    protected final ResourceType upkeepResourceType;
    protected final int upkeepCost;
    protected final ResourceType producedResourceType;

    public Building(Hex currentHex, int workerCapacity, int visionRadius, ResourceType upkeepResourceType, int upkeepCost, ResourceType producedResourceType) {
        this.currentHex = currentHex;
        this.workerCapacity = workerCapacity;
        this.visionRadius = visionRadius;
        this.upkeepResourceType = upkeepResourceType;
        this.upkeepCost = upkeepCost;
        this.producedResourceType = producedResourceType;

        this.isActive = true;
        this.missedUpkeepTurns = 0;
        this.stationedWorkers = new ArrayList<>();

        if (currentHex != null) {
            currentHex.setBuilding(this);
        }
    }

    public boolean stationWorker(Worker worker) {
        if (isActive && stationedWorkers.size() < workerCapacity) {
            stationedWorkers.add(worker);
            return true;
        }
        return false;
    }

    public void removeWorker(Worker worker) {
        stationedWorkers.remove(worker);
    }

    public void handleMissedUpkeep() {
        this.missedUpkeepTurns++;
        if (this.missedUpkeepTurns >= 3) {
            this.destroy();
        }
    }

    public void resetMissedUpkeep() {
        this.missedUpkeepTurns = 0;
    }

    public void destroy() {
        this.isActive = false;

        for (Worker worker : stationedWorkers) {
            worker.leave();
        }
        stationedWorkers.clear();

        if (this.currentHex != null) {
            this.currentHex.setBuilding(null);
            this.currentHex = null;
        }
    }

    public abstract void produceResources();

    public boolean isActive() { return isActive; }
    public Hex getCurrentHex() { return currentHex; }
    public int getWorkerCapacity() { return workerCapacity; }
    public List<Worker> getStationedWorkers() { return stationedWorkers; }
    public ResourceType getUpkeepResourceType() { return upkeepResourceType; }
    public int getUpkeepCost() { return upkeepCost; }
    public int getVisionRadius() { return visionRadius; }
    public ResourceType getProducedResourceType() { return producedResourceType; }
}