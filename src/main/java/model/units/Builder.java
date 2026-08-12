package model.units;

import model.map.Hex;

public class Builder extends Unit {

    private int charges;

    public Builder(Hex startHex) {
        super(2, 1, startHex, 1);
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
