package model.units;

import model.map.Hex;
import model.buildings.Building;

public class Worker extends Unit {

    private boolean isWorking;
    private Building workplace;

    public Worker(Hex startHex) {
        // اختصاص مقادیر: maxAP=2, visionRadius=1, startHex, foodUpkeep=1
        super(2, 1, startHex, 1);
        this.isWorking = false;
        this.workplace = null;
    }

    public boolean canStation(int apCost) {
        return apCost > 0 && isAlive && !isWorking && this.actionPoints >= apCost;
    }

    public boolean startWorkingAt(Building building, int apCost) {
        if (building == null || building.getCurrentHex() != currentHex || !canStation(apCost)) {
            return false;
        }
        this.decreaseActionPoints(apCost);
        this.isWorking = true;
        this.workplace = building;
        return true;
    }

    public void stopWorkingAt(Building building) {
        if (workplace == building) {
            workplace = null;
            isWorking = false;
        }
    }

    public boolean isWorking() {
        return isWorking;
    }

    public Building getWorkplace() {
        return workplace;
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
