package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Galley extends NavalMilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public Galley(OwnerId ownerId, Hex startHex) {
        super(ownerId, 3, 3, startHex, 1, MilitaryUnitKind.GALLEY);
    }
}
