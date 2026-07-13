package model.units;

import model.map.Hex;

public class Worker extends Unit {

    private boolean isWorking;

    public Worker(Hex startHex) {
        // اختصاص مقادیر: maxAP=2, visionRadius=1, startHex, foodUpkeep=1
        super(2, 1, startHex, 1);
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