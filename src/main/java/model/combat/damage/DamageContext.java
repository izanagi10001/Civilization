package model.combat.damage;

import model.entity.EntityId;
import model.units.MilitaryUnit;
import model.units.Bear;

import java.util.ArrayList;
import java.util.List;

final class DamageContext {
    private int remainingHits;
    private final int initialHits;
    private final List<MilitaryUnit> units;
    private final List<EntityId> defeatedUnitIds = new ArrayList<>();

    DamageContext(int hits, List<MilitaryUnit> units) {
        if (hits < 0) throw new IllegalArgumentException("hits");
        remainingHits = hits;
        initialHits = hits;
        this.units = units;
    }

    boolean hasRemainingHits() {
        return remainingHits > 0;
    }

    void applyHit(MilitaryUnit unit) {
        if (!hasRemainingHits() || unit == null || !unit.isAlive()) return;
        EntityId unitId = unit.getId();
        unit.applyDamage(unit instanceof Bear ? 20 : 1);
        remainingHits--;
        if (!unit.isAlive()) defeatedUnitIds.add(unitId);
    }

    List<MilitaryUnit> units() {
        return units;
    }

    DamageReport report() {
        return new DamageReport(initialHits - remainingHits, defeatedUnitIds);
    }
}
