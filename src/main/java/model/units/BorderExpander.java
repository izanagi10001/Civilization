package model.units;

import model.map.Hex;

public class BorderExpander extends Unit {

    public BorderExpander(Hex startHex) {
        super(2, 1, startHex, 1);
    }

    public boolean canExpand(int apCost) {
        return isAlive && this.actionPoints >= apCost;
    }

    public void expand() {
        this.consume();
    }
}