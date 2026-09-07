package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Swordsman extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int BEAR_ATTACK_ROLL_BONUS = 1;

    public Swordsman(OwnerId ownerId, Hex startHex) {
        super(ownerId, 2, 2, startHex, 1, MilitaryUnitKind.SWORDSMAN);
    }
}
