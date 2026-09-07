package model.buildings;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.OwnedEntity;
import model.entity.OwnerId;
import model.combat.CombatStructure;
import model.map.Hex;
import model.resources.ResourceType;
import model.units.Worker;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public abstract class Building implements OwnedEntity, CombatStructure, Serializable {
    @Serial
    private static final long serialVersionUID = 4L;
    private static final int DEFAULT_MAX_HIT_POINTS = 100;
    public static final int MAX_CONSECUTIVE_MISSED_UPKEEP_TURNS = 5;

    private final EntityId id;
    private Instant createdAt;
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
    private int hitPoints;
    private int maxHitPoints;
    private int defense;
    private int disabledThroughTurn;

    protected Building(OwnerId ownerId, int workerCapacity, int visionRadius, ResourceType upkeepResourceType,
                       int upkeepCost, ResourceType producedResourceType) {
        this(ownerId, workerCapacity, visionRadius, upkeepResourceType, upkeepCost, producedResourceType,
                DEFAULT_MAX_HIT_POINTS, 0);
    }

    protected Building(OwnerId ownerId, int workerCapacity, int visionRadius, ResourceType upkeepResourceType,
                       int upkeepCost, ResourceType producedResourceType, int maxHitPoints, int defense) {
        if (workerCapacity < 0 || visionRadius < 0 || upkeepCost < 0) {
            throw new IllegalArgumentException("Building values cannot be negative");
        }
        if (maxHitPoints <= 0 || defense < 0) throw new IllegalArgumentException("Invalid combat values");
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.workerCapacity = workerCapacity;
        this.visionRadius = visionRadius;
        this.upkeepResourceType = upkeepResourceType;
        this.upkeepCost = upkeepCost;
        this.producedResourceType = producedResourceType;
        this.maxHitPoints = maxHitPoints;
        this.hitPoints = maxHitPoints;
        this.defense = defense;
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
        if (missedUpkeepTurns >= MAX_CONSECUTIVE_MISSED_UPKEEP_TURNS) destroy();
    }

    public final void resetMissedUpkeep() {
        missedUpkeepTurns = 0;
    }

    public final void disableThroughTurn(int turn) {
        disabledThroughTurn = Math.max(disabledThroughTurn, turn);
    }

    public final boolean isOperationalAt(int turn) {
        return active && turn > disabledThroughTurn;
    }

    public final int getDisabledThroughTurn() {
        return disabledThroughTurn;
    }

    public final void destroy() {
        if (!active) return;
        active = false;
        hitPoints = 0;
        for (Worker worker : List.copyOf(stationedWorkers)) removeWorker(worker);
        if (currentHex != null) {
            currentHex.setBuilding(null);
            currentHex = null;
        }
    }

    @Override
    public int applyDamage(int incomingDamage) {
        if (incomingDamage < 0) throw new IllegalArgumentException("incomingDamage");
        return applyRawDamage(Math.max(0, incomingDamage - defense));
    }

    @Override
    public int applySiegeDamage(int incomingDamage) {
        if (incomingDamage < 0) throw new IllegalArgumentException("incomingDamage");
        return applyRawDamage(incomingDamage);
    }

    public int heal(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        if (!active) return 0;
        int previousHitPoints = hitPoints;
        hitPoints = Math.min(maxHitPoints, hitPoints + amount);
        return hitPoints - previousHitPoints;
    }

    protected final void improveDefenses(int improvedMaxHitPoints, int improvedDefense, int healing) {
        if (improvedMaxHitPoints < maxHitPoints || improvedDefense < defense || healing < 0) {
            throw new IllegalArgumentException("Defensive improvements cannot reduce existing values");
        }
        maxHitPoints = improvedMaxHitPoints;
        defense = improvedDefense;
        heal(healing);
    }

    private int applyRawDamage(int damage) {
        if (!active || damage == 0) return 0;
        int appliedDamage = Math.min(hitPoints, damage);
        hitPoints -= appliedDamage;
        if (hitPoints == 0) destroy();
        return appliedDamage;
    }

    public int produceResources() { return 0; }

    @Override
    public EntityId getId() { return id; }
    @Override
    public Instant getCreatedAt() { return EntityTime.restore(createdAt); }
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
    @Override
    public int getHitPoints() { return hitPoints; }
    @Override
    public int getMaxHitPoints() { return maxHitPoints; }
    public int getDefense() { return defense; }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}
