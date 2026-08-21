package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class Builder extends Unit {
    @Serial
    private static final long serialVersionUID = 1L;

    private int charges;

    public Builder(OwnerId ownerId, Hex startHex) {
        super(ownerId, 2, 1, startHex, 1);
        this.charges = 3;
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
