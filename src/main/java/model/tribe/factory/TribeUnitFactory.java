package model.tribe.factory;

import model.map.Hex;
import model.tribe.Tribe;
import model.units.Archer;
import model.units.MilitaryUnit;
import model.units.Swordsman;

public final class TribeUnitFactory {
    private TribeUnitFactory() {
    }

    public static MilitaryUnit createGuardian(Tribe tribe, Hex startHex, int sequence) {
        if (tribe == null || startHex == null) throw new IllegalArgumentException("tribe and startHex are required");
        return switch (tribe.getType()) {
            case WARRIOR -> sequence % 2 == 0
                    ? new Archer(tribe.getOwnerId(), startHex)
                    : new Swordsman(tribe.getOwnerId(), startHex);
            case TRADER, COASTAL -> new Archer(tribe.getOwnerId(), startHex);
            case FARMER, MOUNTAIN -> new Swordsman(tribe.getOwnerId(), startHex);
        };
    }
}
