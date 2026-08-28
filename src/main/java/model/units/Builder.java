package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class Builder extends Unit {
    private static final int BASE_ACTION_POINTS = 4;
    public static final int MAX_BUILD_CHARGES = 3;
    @Serial
    private static final long serialVersionUID = 1L;

    private int charges;

    public Builder(OwnerId ownerId, Hex startHex) {
        super(ownerId, BASE_ACTION_POINTS, 1, startHex, 1);
        this.charges = MAX_BUILD_CHARGES;
    }

    @Override
    public int getMaxActionPoints() {
        return BASE_ACTION_POINTS;
    }

    public boolean canBuild(int apCost) {
        return apCost > 0 && isAlive && this.actionPoints >= apCost && this.charges > 0;
    }

    public void build(int apCost) {
        if (!canBuild(apCost)) throw new IllegalStateException("Builder needs AP and a remaining build charge");
        this.decreaseActionPoints(apCost);
        this.charges--;

        if (this.charges <= 0) {
            this.consume();
        }
    }

    public int getCharges() {
        return charges;
    }
}
