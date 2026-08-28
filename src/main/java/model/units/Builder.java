package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class Builder extends Unit {
    private static final int BASE_ACTION_POINTS = 6;
    @Serial
    private static final long serialVersionUID = 1L;

    private int charges;

    public Builder(OwnerId ownerId, Hex startHex) {
        super(ownerId, BASE_ACTION_POINTS, 1, startHex, 1);
        this.charges = 3;
    }

    @Override
    public int getMaxActionPoints() {
        return Math.max(BASE_ACTION_POINTS, super.getMaxActionPoints());
    }

    public boolean canBuild(int apCost) {
        return apCost > 0 && isAlive && this.actionPoints >= apCost && this.charges > 0;
    }

    public void build(int apCost) {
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
