package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Bear extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int ATTACK_DAMAGE = 35;

    private final Hex denHex;

    public Bear(OwnerId ownerId, Hex denHex, Hex startHex) {
        super(ownerId, 2, 1, startHex, 0, 120, MilitaryUnitKind.BEAR);
        this.denHex = denHex;
    }

    public Hex getDenHex() {
        return denHex;
    }
}
