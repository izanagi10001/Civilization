package model.combat;

import model.map.Hex;
import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.List;

public final class CombatForceSelector {
    public List<MilitaryUnit> selectAttackers(Hex hex, int distance) {
        if (hex == null) return List.of();
        return hex.getUnits().stream()
                .filter(MilitaryUnit.class::isInstance)
                .map(MilitaryUnit.class::cast)
                .filter(unit -> unit.canAttackAtDistance(distance))
                .filter(unit -> distance == 1
                        || unit.getKind() == MilitaryUnitKind.ARCHER
                        || unit.getKind() == MilitaryUnitKind.CATAPULT
                        || unit.getKind() == MilitaryUnitKind.PIRATE)
                .toList();
    }

    public List<MilitaryUnit> selectDefenders(Hex hex) {
        if (hex == null) return List.of();
        return hex.getUnits().stream()
                .filter(MilitaryUnit.class::isInstance)
                .map(MilitaryUnit.class::cast)
                .filter(MilitaryUnit::isAlive)
                .toList();
    }
}
