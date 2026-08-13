package model.buildings;

import model.entity.EntityId;
import model.entity.OwnedEntity;
import model.entity.OwnerId;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Worker;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public abstract class Building implements OwnedEntity, Serializable {
    @Serial
    private static final long serialVersionUID = 2L;

    private final EntityId id;
    private final OwnerId ownerId;
    private Hex currentHex;
    private boolean active;
    private int missedUpkeepTurns;
    private final List<Worker> stationedWorkers;

    private final int workerCapacity;
    private final int visionRadius;
    private final ResourceType upkeepResourceType;
    private final int upkeepCost;
    private final ResourceType producedResourceType;

    protected Building(OwnerId ownerId, int workerCapacity, int visionRadius, ResourceType upkeepResourceType,
                       int upkeepCost, ResourceType producedResourceType) {
        if (workerCapacity < 0 || visionRadius < 0 || upkeepCost < 0) {
            throw new IllegalArgumentException("Building values cannot be negative");
        }
        this.id = EntityId.create();
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.workerCapacity = workerCapacity;
        this.visionRadius = visionRadius;
        this.upkeepResourceType = upkeepResourceType;
        this.upkeepCost = upkeepCost;
        this.producedResourceType = producedResourceType;
        active = true;
        stationedWorkers = new ArrayList<>();
    }

    public final boolean placeOn(Hex target) {
        if (!active || currentHex != null || target == null || target.getBuilding() != null) {
            return false;
        }
        currentHex = target;
        target.setBuilding(this);
        return true;
    }

    public final boolean stationWorker(Worker worker, int actionPointCost) {
        if (!active || worker == null || !worker.isOwnedBy(ownerId) || currentHex == null
                || worker.getCurrentHex() != currentHex
                || stationedWorkers.size() >= workerCapacity || stationedWorkers.contains(worker)) {
            return false;
        }
        if (!worker.startWorkingAt(this, actionPointCost)) {
            return false;
        }
        stationedWorkers.add(worker);
        return true;
    }

    public final boolean removeWorker(Worker worker) {
        if (worker == null || !stationedWorkers.remove(worker)) {
            return false;
        }
        worker.stopWorkingAt(this);
        return true;
    }

    public final void handleMissedUpkeep() {
        missedUpkeepTurns++;
        if (missedUpkeepTurns >= 3) destroy();
    }

    public final void resetMissedUpkeep() {
        missedUpkeepTurns = 0;
    }

    public final void destroy() {
        if (!active) return;
        active = false;
        for (Worker worker : List.copyOf(stationedWorkers)) removeWorker(worker);
        if (currentHex != null) {
            currentHex.setBuilding(null);
            currentHex = null;
        }
    }

    public abstract int produceResources();

    @Override
    public EntityId getId() { return id; }
    @Override
    public OwnerId getOwnerId() { return ownerId; }
    public boolean isActive() { return active; }
    public Hex getCurrentHex() { return currentHex; }
    public int getWorkerCapacity() { return workerCapacity; }
    public List<Worker> getStationedWorkers() { return Collections.unmodifiableList(stationedWorkers); }
    public ResourceType getUpkeepResourceType() { return upkeepResourceType; }
    public int getUpkeepCost() { return upkeepCost; }
    public int getVisionRadius() { return visionRadius; }
    public ResourceType getProducedResourceType() { return producedResourceType; }
}
