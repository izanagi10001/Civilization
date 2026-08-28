package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class BorderExpander extends Unit {
    private static final int BASE_ACTION_POINTS = 6;
    @Serial
    private static final long serialVersionUID = 1L;

    public BorderExpander(OwnerId ownerId, Hex startHex) {
        super(ownerId, BASE_ACTION_POINTS, 1, startHex, 1);
    }

    @Override
    public int getMaxActionPoints() {
        return Math.max(BASE_ACTION_POINTS, super.getMaxActionPoints());
    }

    public boolean canExpand(int apCost) {
        return apCost > 0 && isAlive && this.actionPoints >= apCost;
    }

    public void expand() {
        this.consume();
    }
}
