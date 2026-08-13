package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class BorderExpander extends Unit {
    @Serial
    private static final long serialVersionUID = 1L;

    public BorderExpander(OwnerId ownerId, Hex startHex) {
        super(ownerId, 2, 1, startHex, 1);
    }

    public boolean canExpand(int apCost) {
        return apCost > 0 && isAlive && this.actionPoints >= apCost;
    }

    public void expand() {
        this.consume();
    }
}
