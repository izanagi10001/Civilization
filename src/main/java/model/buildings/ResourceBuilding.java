package model.buildings;

import model.entity.OwnerId;
import model.resources.ResourceType;

import java.io.Serial;

/** Shared production algorithm for buildings that extract a finite hex resource. */
public abstract class ResourceBuilding extends Building {
    @Serial
    private static final long serialVersionUID = 1L;

    private final int baseProductionRate;
    private int lastTurnYield;

    protected ResourceBuilding(
            OwnerId ownerId,
            int workerCapacity,
            int visionRadius,
            ResourceType upkeepType,
            int upkeepCost,
            ResourceType producedType,
            int baseProductionRate
    ) {
        super(ownerId, workerCapacity, visionRadius, upkeepType, upkeepCost, producedType);
        if (baseProductionRate < 0) throw new IllegalArgumentException("baseProductionRate");
        this.baseProductionRate = baseProductionRate;
    }

    @Override
    public final int produceResources() {
        if (!isActive() || getCurrentHex() == null) {
            lastTurnYield = 0;
            return 0;
        }
        int potentialYield = getStationedWorkers().size() * baseProductionRate;
        lastTurnYield = (int) Math.min(getCurrentHex().getResourceCapacity(), potentialYield);
        getCurrentHex().decreaseResource(lastTurnYield);
        return lastTurnYield;
    }

    public final int getLastTurnYield() {
        return lastTurnYield;
    }
}
