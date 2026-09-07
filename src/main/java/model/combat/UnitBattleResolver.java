package model.combat;

import model.combat.damage.DamageReport;
import model.combat.damage.MilitaryDamageChain;
import model.entity.EntityId;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.Hex;
import model.units.MilitaryUnit;
import model.units.Bear;
import model.units.MilitaryUnitKind;
import model.units.Swordsman;
import model.tribe.mission.TribeMissionProgressService;
import model.tribe.TribeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class UnitBattleResolver {
    private final GameState state;
    private final CombatRangeCalculator rangeCalculator;
    private final CombatForceSelector forceSelector;
    private final CombatDiceService diceService;
    private final MilitaryDamageChain damageChain;
    private final WildlifeCounterattackResolver wildlifeCounterattackResolver;

    public UnitBattleResolver(GameState state, CombatRangeCalculator rangeCalculator,
                              CombatForceSelector forceSelector, CombatDiceService diceService,
                              MilitaryDamageChain damageChain) {
        this.state = Objects.requireNonNull(state, "state");
        this.rangeCalculator = Objects.requireNonNull(rangeCalculator, "rangeCalculator");
        this.forceSelector = Objects.requireNonNull(forceSelector, "forceSelector");
        this.diceService = Objects.requireNonNull(diceService, "diceService");
        this.damageChain = Objects.requireNonNull(damageChain, "damageChain");
        wildlifeCounterattackResolver = new WildlifeCounterattackResolver(damageChain);
    }

    public CombatResult resolve(Hex attackerHex, Hex defenderHex) {
        return resolveFor(state.getPlayerId(), attackerHex, defenderHex);
    }

    public CombatResult resolveFor(OwnerId attackingOwnerId, Hex attackerHex, Hex defenderHex) {
        int distance = rangeCalculator.distance(state.getGameMap(), attackerHex, defenderHex);
        if (distance < 1 || distance > 2) return CombatResult.rejected("Target must be one or two hexes away");
        List<MilitaryUnit> attackers = forceSelector.selectAttackers(attackerHex, distance).stream()
                .filter(unit -> unit.getKind().rollsWhenAttackingUnits())
                .toList();
        List<MilitaryUnit> defenders = forceSelector.selectDefenders(defenderHex);
        Optional<String> failure = validate(attackingOwnerId, attackerHex, defenderHex, attackers, defenders);
        if (failure.isPresent()) return CombatResult.rejected(failure.get());

        if (attackingOwnerId.equals(state.getPlayerId())) CombatDiplomacy.declareWar(state, defenders);

        attackers.forEach(MilitaryUnit::consumeAttackAction);
        boolean wildlifeBattle = defenders.stream().allMatch(Bear.class::isInstance);
        if (!wildlifeBattle) defenders.stream()
                .filter(unit -> unit.getKind().rollsWhenDefendingUnits()).forEach(MilitaryUnit::consumeAttackAction);
        int defenderModifier = distance == 1 ? wallDefenseBonus(attackerHex, defenderHex, defenders.get(0)) : 0;
        int sharedAttackerModifier = attackingOwnerId.equals(state.getPlayerId())
                && state.isNearAlliedCamp(TribeType.WARRIOR, attackerHex, 3) ? 1 : 0;
        List<CombatDieRoll> attackerRolls = wildlifeBattle
                ? diceService.rollAttackDiceByKind(attackers, kind -> sharedAttackerModifier
                + (kind == MilitaryUnitKind.SWORDSMAN ? Swordsman.BEAR_ATTACK_ROLL_BONUS : 0))
                : diceService.rollAttackDice(attackers, sharedAttackerModifier);
        List<CombatDieRoll> defenderRolls = diceService.rollDefenseDice(defenders, defenderModifier);
        List<CombatDiceComparison> comparisons = diceService.compare(attackerRolls, defenderRolls);
        int attackerHits = (int) comparisons.stream()
                .filter(comparison -> comparison.winner() == CombatSide.DEFENDER)
                .count();
        int defenderHits = (int) comparisons.stream()
                .filter(comparison -> comparison.winner() == CombatSide.ATTACKER)
                .count();
        DamageReport attackerDamage;
        DamageReport defenderDamage;
        String message = "Unit battle resolved";
        if (wildlifeBattle) {
            List<Bear> bears = defenders.stream().map(Bear.class::cast).toList();
            WildlifeCounterattackResolver.Outcome counterattack = wildlifeCounterattackResolver.resolve(
                    state.getCurrentTurn(), distance, attackerHits, attackers, bears);
            attackerDamage = counterattack.damage();
            Bear struckBear = bears.get(0);
            defenderDamage = damageChain.applyHitPointDamage(
                    defenderHits, Bear.ATTACK_DAMAGE, defenders);
            String strike = defenderDamage.hitPointDamage() == 0
                    ? "Player dealt no damage to the bear."
                    : "Player strike dealt " + defenderDamage.hitPointDamage() + " HP to the bear; "
                    + struckBear.getHitPoints() + "/" + struckBear.getMaxHitPoints() + " HP remain.";
            message = strike + " " + counterattack.message();
        } else {
            attackerDamage = damageChain.apply(attackerHits, attackers);
            defenderDamage = damageChain.apply(defenderHits, defenders);
        }
        if (attackingOwnerId.equals(state.getPlayerId())) {
            new TribeMissionProgressService().recordPlayerVictories(
                    state, defenderHex, defenderDamage.defeatedUnitIds().size());
        }
        state.purgeDeadUnits();
        List<EntityId> defeatedIds = new ArrayList<>(attackerDamage.defeatedUnitIds());
        defeatedIds.addAll(defenderDamage.defeatedUnitIds());
        return new CombatResult(true, message, CombatTargetType.UNIT_STACK, distance,
                attackerRolls, defenderRolls, comparisons, attackerDamage.hitsApplied(),
                defenderDamage.hitsApplied(), 0, defeatedIds, false);
    }

    private Optional<String> validate(OwnerId attackingOwnerId, Hex attackerHex, Hex defenderHex,
                                      List<MilitaryUnit> attackers, List<MilitaryUnit> defenders) {
        if (attackingOwnerId == null) return Optional.of("An attacking owner is required");
        if (attackerHex == defenderHex) return Optional.of("Attacker and defender hexes must differ");
        if (attackers.isEmpty()) return Optional.of("No military unit can attack at this distance");
        if (defenders.isEmpty()) return Optional.of("The target has no defending military units");
        if (attackers.stream().anyMatch(unit -> !unit.isOwnedBy(attackingOwnerId))) {
            return Optional.of("All attacking units must share the attacking owner");
        }
        if (attackers.stream().anyMatch(Bear.class::isInstance)) {
            return Optional.of("Wildlife attacks must use wildlife turn behavior");
        }
        if (defenders.stream().anyMatch(unit -> unit.isOwnedBy(attackingOwnerId))) {
            return Optional.of("Friendly units cannot be attacked");
        }
        boolean anyBear = defenders.stream().anyMatch(Bear.class::isInstance);
        if (anyBear && defenders.stream().anyMatch(unit -> !(unit instanceof Bear))) {
            return Optional.of("Wildlife and army defenders cannot share one combat stack");
        }
        return Optional.empty();
    }

    private int wallDefenseBonus(Hex attackerHex, Hex defenderHex, MilitaryUnit defender) {
        return state.getGameMap().getEdge(attackerHex, defenderHex)
                .map(edge -> edge.getDefenseBonus(defenderHex, defender.getOwnerId()))
                .orElse(0);
    }
}
