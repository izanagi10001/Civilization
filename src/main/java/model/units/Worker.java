package model.units;

import model.map.Hex;

public class Worker extends Unit {

    private boolean isWorking;

    public Worker(int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep) {
        super(maxActionPoints, visionRadius, startHex, foodUpkeep);
        this.isWorking = false;
    }

    public boolean canStation(int apCost) {
        return isAlive && !isWorking && this.actionPoints >= apCost;
    }

    public void station(int apCost) {
        this.decreaseActionPoints(apCost);
        this.isWorking = true;
    }

    public void leave() {
        this.isWorking = false;
    }

    public boolean isWorking() {
        return isWorking;
    }

    @Override
    public void resetActionPoints() {
        if (!isWorking) {
            super.resetActionPoints();
        } else {
            this.actionPoints = 0;
        }
    }
}