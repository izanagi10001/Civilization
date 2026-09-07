package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public class Explorer extends Unit {
    private static final int BASE_ACTION_POINTS = 5;
    @Serial
    private static final long serialVersionUID = 1L;

    public Explorer(OwnerId ownerId, Hex startHex) {
        super(ownerId, BASE_ACTION_POINTS, 3, startHex, 1);
    }

    @Override
    public int getMaxActionPoints() {
        return BASE_ACTION_POINTS;
    }
}
