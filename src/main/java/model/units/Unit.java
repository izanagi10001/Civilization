package model.units;

import model.map.Hex;
import model.map.HexUtils;

import java.io.Serial;
import java.io.Serializable;

public abstract class Unit implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    protected int actionPoints;
    protected final int maxActionPoints;
    protected final int foodUpkeep;
    protected Hex currentHex;
    protected boolean isAlive;
    protected final int visionRadius;

    protected Unit(int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep) {
        if (maxActionPoints <= 0 || visionRadius < 0 || foodUpkeep < 0) {
            throw new IllegalArgumentException("Invalid unit values");
        }
        this.maxActionPoints = maxActionPoints;
        this.actionPoints = maxActionPoints;
        this.visionRadius = visionRadius;
        this.foodUpkeep = foodUpkeep;
        this.isAlive = true;
        if (startHex != null && !placeAt(startHex)) {
            throw new IllegalArgumentException("Start hex is occupied");
        }
    }

    public boolean move(Hex target, int actionPointCost, Hex[][] map) {
        if (!canMoveTo(target, actionPointCost) || map == null) return false;
        currentHex.setUnit(null);
        currentHex = target;
        currentHex.setUnit(this);
        decreaseActionPoints(actionPointCost);
        HexUtils.revealFogOfWar(currentHex, visionRadius, map);
        return true;
    }

    public boolean placeAt(Hex target) {
        if (!isAlive || currentHex != null || target == null || target.getUnit() != null) return false;
        currentHex = target;
        target.setUnit(this);
        return true;
    }

    public void applyStarvationPenalty() {
        if (isAlive) actionPoints /= 2;
    }

    public void decreaseActionPoints(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        actionPoints = Math.max(0, actionPoints - amount);
    }

    public void resetActionPoints() {
        actionPoints = maxActionPoints;
    }

    public void consume() {
        isAlive = false;
        if (currentHex != null) currentHex.setUnit(null);
        currentHex = null;
    }

    public boolean isAlive() { return isAlive; }
    public Hex getCurrentHex() { return currentHex; }
    public int getFoodUpkeep() { return foodUpkeep; }
    public int getMaxActionPoints() { return maxActionPoints; }
    public int getActionPoints() { return actionPoints; }
    public int getVisionRadius() { return visionRadius; }

    private boolean canMoveTo(Hex target, int actionPointCost) {
        return isAlive
                && currentHex != null
                && target != null
                && target != currentHex
                && target.getUnit() == null
                && actionPointCost > 0
                && actionPoints >= actionPointCost;
    }
}
