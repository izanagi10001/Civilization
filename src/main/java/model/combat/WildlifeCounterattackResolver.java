package model.combat;

import model.combat.damage.DamageReport;
import model.combat.damage.MilitaryDamageChain;
import model.units.Bear;
import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.List;
import java.util.Objects;

final class WildlifeCounterattackResolver {
    private final MilitaryDamageChain damageChain;

    WildlifeCounterattackResolver(MilitaryDamageChain damageChain) {
        this.damageChain = Objects.requireNonNull(damageChain, "damageChain");
    }

    Outcome resolve(int turn, int distance, int winningDefenseDice,
                    List<MilitaryUnit> attackers, List<Bear> bears) {
        bears.forEach(bear -> bear.prepareForCombatTurn(turn));
        if (winningDefenseDice == 0) {
            spendDefenseActions(bears, null);
            return Outcome.none("Player attack won; no bear counterattack.");
        }
        if (distance > MilitaryUnitKind.BEAR.getAttackRange()) {
            spendDefenseActions(bears, null);
            return Outcome.none("Bear defended, but cannot counterattack from this range.");
        }
        if (bears.stream().noneMatch(bear -> bear.isReadyToAct(turn))) {
            spendDefenseActions(bears, null);
            return Outcome.none("Bear defended, but is still emerging and cannot counterattack yet.");
        }
        Bear responder = bears.stream().filter(bear -> bear.canAttackInTurn(turn)).findFirst().orElse(null);
        if (responder == null || !responder.consumeAttackInTurn(turn)) {
            spendDefenseActions(bears, null);
            return Outcome.none("Bear defended, but has no AP or counterattack left this turn.");
        }
        spendDefenseActions(bears, responder);
        DamageReport damage = damageChain.applyHitPointDamage(1, Bear.ATTACK_DAMAGE, attackers);
        String message = "Bear counterattack dealt " + damage.hitPointDamage() + " HP"
                + (damage.defeatedUnitIds().isEmpty() ? "; the military unit survived." : "; the military unit fell.");
        return new Outcome(damage, message);
    }

    private void spendDefenseActions(List<Bear> bears, Bear responder) {
        bears.stream().filter(bear -> bear != responder).forEach(MilitaryUnit::consumeAttackAction);
    }

    record Outcome(DamageReport damage, String message) {
        Outcome {
            Objects.requireNonNull(damage, "damage");
            Objects.requireNonNull(message, "message");
        }

        static Outcome none(String message) {
            return new Outcome(new DamageReport(0, 0, List.of()), message);
        }
    }
}
