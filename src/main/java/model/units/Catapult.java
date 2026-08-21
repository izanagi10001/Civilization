package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Catapult extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public Catapult(OwnerId ownerId, Hex startHex) {
        super(ownerId, 2, 2, startHex, 2, 50, MilitaryUnitKind.CATAPULT);
    }
}
