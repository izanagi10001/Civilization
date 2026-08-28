package model.units;

import model.buildings.Building;
import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class Worker extends Unit {
    private static final int BASE_ACTION_POINTS = 6;
    @Serial
    private static final long serialVersionUID = 1L;

    private boolean isWorking;
    private Building workplace;

    public Worker(OwnerId ownerId, Hex startHex) {
        super(ownerId, BASE_ACTION_POINTS, 1, startHex, 1);
        this.isWorking = false;
        this.workplace = null;
    }

    @Override
    public int getMaxActionPoints() {
        return Math.max(BASE_ACTION_POINTS, super.getMaxActionPoints());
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
