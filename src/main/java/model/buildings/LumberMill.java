package model.buildings;

import model.resources.ResourceType;
import model.map.Hex;

public class LumberMill extends Building {

    private final int baseProductionRate;
    private int lastTurnYield;

    public LumberMill(Hex currentHex) {
        super(currentHex, 2, 1, ResourceType.WOOD, 1, ResourceType.WOOD);
        this.baseProductionRate = 2;
        this.lastTurnYield = 0;
    }

    @Override
    public void produceResources() {
        if (!isActive) {
            lastTurnYield = 0;
            return;
        }

        int potentialYield = stationedWorkers.size() * baseProductionRate;
        double availableResource = currentHex.getResourceCapacity();

        if (availableResource >= potentialYield) {
            currentHex.decreaseResource(potentialYield);
            lastTurnYield = potentialYield;
        } else {
            lastTurnYield = (int) availableResource;
            currentHex.decreaseResource(lastTurnYield);
        }
    }

    public int getLastTurnYield() {
        return lastTurnYield;
    }
}