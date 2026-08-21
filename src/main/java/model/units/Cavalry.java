package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Cavalry extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public Cavalry(OwnerId ownerId, Hex startHex) {
        super(ownerId, 4, 3, startHex, 2, 2, MilitaryUnitKind.CAVALRY);
    }
}
