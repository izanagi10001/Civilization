package model.combat.damage;

import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.List;

public final class MilitaryDamageChain {
    private final DamageHandler firstHandler;

    public MilitaryDamageChain() {
        firstHandler = new MilitaryKindDamageHandler(MilitaryUnitKind.SWORDSMAN,
                new MilitaryKindDamageHandler(MilitaryUnitKind.ARCHER,
                        new MilitaryKindDamageHandler(MilitaryUnitKind.CAVALRY,
                                new MilitaryKindDamageHandler(MilitaryUnitKind.CATAPULT,
                                        new MilitaryKindDamageHandler(MilitaryUnitKind.GALLEY,
                                                new MilitaryKindDamageHandler(MilitaryUnitKind.PIRATE,
                                                        new MilitaryKindDamageHandler(MilitaryUnitKind.BEAR, null)))))));
    }

    public DamageReport apply(int hits, List<MilitaryUnit> units) {
        DamageContext context = new DamageContext(hits, List.copyOf(units));
        firstHandler.handle(context);
        return context.report();
    }

    public DamageReport applyHitPointDamage(int hits, int damagePerHit, List<MilitaryUnit> units) {
        if (damagePerHit < 0) throw new IllegalArgumentException("damagePerHit");
        DamageContext context = new DamageContext(hits, units, unit -> unit.applyDamage(damagePerHit));
        firstHandler.handle(context);
        return context.report();
    }
}
