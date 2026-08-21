package model.combat.damage;

import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.List;
import java.util.Objects;

final class MilitaryKindDamageHandler implements DamageHandler {
    private final MilitaryUnitKind kind;
    private final DamageHandler next;

    MilitaryKindDamageHandler(MilitaryUnitKind kind, DamageHandler next) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.next = next;
    }

    @Override
    public void handle(DamageContext context) {
        List<MilitaryUnit> candidates = context.units().stream()
                .filter(MilitaryUnit::isAlive)
                .filter(unit -> unit.getKind() == kind)
                .toList();
        for (MilitaryUnit unit : candidates) {
            while (context.hasRemainingHits() && unit.isAlive()) context.applyHit(unit);
        }
        if (context.hasRemainingHits() && next != null) next.handle(context);
    }
}
