package model.combat;

import model.combat.damage.DamageReport;
import model.combat.damage.MilitaryDamageChain;
import model.entity.EntityId;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.Hex;
import model.units.MilitaryUnit;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.Tribe;
import model.tribe.mission.TribeMissionProgressService;
import model.tribe.relation.TribeRelationStatus;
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

    public UnitBattleResolver(GameState state, CombatRangeCalculator rangeCalculator,
                              CombatForceSelector forceSelector, CombatDiceService diceService,
                              MilitaryDamageChain damageChain) {
        this.state = Objects.requireNonNull(state, "state");
        this.rangeCalculator = Objects.requireNonNull(rangeCalculator, "rangeCalculator");
        this.forceSelector = Objects.requireNonNull(forceSelector, "forceSelector");
        this.diceService = Objects.requireNonNull(diceService, "diceService");
        this.damageChain = Objects.requireNonNull(damageChain, "damageChain");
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

        if (attackingOwnerId.equals(state.getPlayerId())) declareWarOnDefendingTribe(defenders);

        attackers.forEach(MilitaryUnit::consumeAttackAction);
        defenders.stream()
                .filter(unit -> unit.getKind().rollsWhenDefendingUnits())
                .forEach(MilitaryUnit::consumeAttackAction);
        int defenderModifier = distance == 1 ? wallDefenseBonus(attackerHex, defenderHex, defenders.get(0)) : 0;
        int attackerModifier = attackingOwnerId.equals(state.getPlayerId())
                && state.isNearAlliedCamp(TribeType.WARRIOR, attackerHex, 3) ? 1 : 0;
        List<CombatDieRoll> attackerRolls = diceService.rollAttackDice(attackers, attackerModifier);
        List<CombatDieRoll> defenderRolls = diceService.rollDefenseDice(defenders, defenderModifier);
        List<CombatDiceComparison> comparisons = diceService.compare(attackerRolls, defenderRolls);
        int attackerHits = (int) comparisons.stream()
                .filter(comparison -> comparison.winner() == CombatSide.DEFENDER)
                .count();
        int defenderHits = (int) comparisons.stream()
                .filter(comparison -> comparison.winner() == CombatSide.ATTACKER)
                .count();
        DamageReport attackerDamage = damageChain.apply(attackerHits, attackers);
        DamageReport defenderDamage = damageChain.apply(defenderHits, defenders);
        if (attackingOwnerId.equals(state.getPlayerId())) {
            new TribeMissionProgressService().recordPlayerVictories(
                    state, defenderHex, defenderDamage.defeatedUnitIds().size());
        }
        state.purgeDeadUnits();
        List<EntityId> defeatedIds = new ArrayList<>(attackerDamage.defeatedUnitIds());
        defeatedIds.addAll(defenderDamage.defeatedUnitIds());
        return new CombatResult(true, "Unit battle resolved", CombatTargetType.UNIT_STACK, distance,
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
        if (defenders.stream().anyMatch(unit -> unit.isOwnedBy(attackingOwnerId))) {
            return Optional.of("Friendly units cannot be attacked");
        }
        return Optional.empty();
    }

    private void declareWarOnDefendingTribe(List<MilitaryUnit> defenders) {
        for (Tribe tribe : defenders.stream()
                .map(defender -> state.findTribeByOwner(defender.getOwnerId()).orElse(null))
                .filter(Objects::nonNull)
                .distinct()
                .toList()) {
            if (tribe.getRelationStatus() == TribeRelationStatus.ENEMY) continue;
            if (tribe.getRelationStatus() == TribeRelationStatus.ALLIED) {
                state.getHappiness().adjustInstantly(-15);
            } else if (tribe.getRelationStatus() == TribeRelationStatus.FRIENDLY) {
                state.getHappiness().adjustInstantly(-5);
            }
            tribe.declareWar();
            state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                    NotificationType.WAR_DECLARED, "War began with " + tribe.getName() + "."));
        }
    }

    private int wallDefenseBonus(Hex attackerHex, Hex defenderHex, MilitaryUnit defender) {
        return state.getGameMap().getEdge(attackerHex, defenderHex)
                .map(edge -> edge.getDefenseBonus(defenderHex, defender.getOwnerId()))
                .orElse(0);
    }
}
