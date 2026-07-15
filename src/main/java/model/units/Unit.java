package model.units;

import model.map.Hex;
import model.map.HexUtils;

public abstract class Unit {

    protected int actionPoints;
    protected final int maxActionPoints;
    protected final int foodUpkeep;
    protected Hex currentHex;
    protected boolean isAlive;
    protected int visionRadius;

    public Unit(int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep) {
        this.maxActionPoints = maxActionPoints;
        this.actionPoints = maxActionPoints;
        this.visionRadius = visionRadius;
        this.currentHex = startHex;
        this.foodUpkeep = foodUpkeep;
        this.isAlive = true;

        if (startHex != null) {
            startHex.setUnit(this);
        }
    }

    public boolean move(Hex targetHex, int apCost, Hex[][] map) {
        if (!isAlive || this.actionPoints < apCost || targetHex.getUnit() != null) {
            return false;
        }

        if (this.currentHex != null) {
            this.currentHex.setUnit(null);
        }

        this.currentHex = targetHex;
        this.currentHex.setUnit(this);
        this.decreaseActionPoints(apCost);

        HexUtils.revealFogOfWar(this.currentHex, this.visionRadius, map);

        return true;
    }

    public void applyStarvationPenalty() {
        if (isAlive) {
            this.actionPoints = this.actionPoints / 2;
        }
    }

    public boolean isAlive() {
        return isAlive;
    }

    public Hex getCurrentHex() {
        return currentHex;
    }

    public int getFoodUpkeep() {
        return foodUpkeep;
    }

    public int getMaxActionPoints() {
        return maxActionPoints;
    }

    public int getActionPoints() {
        return actionPoints;
    }

    public void setCurrentHex(Hex newHex) {
        this.currentHex = newHex;
    }

    public void decreaseActionPoints(int amount) {
        this.actionPoints -= amount;
        if (this.actionPoints < 0) {
            this.actionPoints = 0;
        }
    }

    public void resetActionPoints() {
        this.actionPoints = maxActionPoints;
    }

    public int getVisionRadius() {
        return visionRadius;
    }

    public void consume() {
        this.isAlive = false;
        if (currentHex != null) {
            this.currentHex.setUnit(null);
        }
        this.setCurrentHex(null);
    }

    public void setHex(Hex targetHex) {
        this.currentHex = targetHex;
    }
}