package model.combat.damage;

import model.entity.EntityId;
import model.units.MilitaryUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

final class DamageContext {
    private int remainingHits;
    private final int initialHits;
    private final List<MilitaryUnit> units;
    private final ToIntFunction<MilitaryUnit> damage;
    private final List<EntityId> defeatedUnitIds = new ArrayList<>();
    private int hitPointDamage;

    DamageContext(int hits, List<MilitaryUnit> units) {
        this(hits, units, MilitaryUnit::applyCombatHit);
    }

    DamageContext(int hits, List<MilitaryUnit> units, ToIntFunction<MilitaryUnit> damage) {
        if (hits < 0) throw new IllegalArgumentException("hits");
        remainingHits = hits;
        initialHits = hits;
        this.units = List.copyOf(units);
        this.damage = damage;
    }

    boolean hasRemainingHits() {
        return remainingHits > 0;
    }

    void applyHit(MilitaryUnit unit) {
        if (!hasRemainingHits() || unit == null || !unit.isAlive()) return;
        EntityId unitId = unit.getId();
        hitPointDamage += damage.applyAsInt(unit);
        remainingHits--;
        if (!unit.isAlive()) defeatedUnitIds.add(unitId);
    }

    List<MilitaryUnit> units() {
        return units;
    }

    DamageReport report() {
        return new DamageReport(initialHits - remainingHits, hitPointDamage, defeatedUnitIds);
    }
}
