package model.units;

import model.map.Hex;

public class BorderExpander extends Unit {

    public BorderExpander(int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep) {
        super(maxActionPoints, visionRadius, startHex, foodUpkeep);
    }

    public boolean canExpand(int apCost) {
        return isAlive && this.actionPoints >= apCost;
    }

    public void expand() {
        this.consume();
    }
}