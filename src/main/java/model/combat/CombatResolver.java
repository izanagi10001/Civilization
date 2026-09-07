package model.combat;

import model.combat.damage.MilitaryDamageChain;
import model.game.GameState;
import model.map.Hex;
import model.entity.OwnerId;

import java.util.Objects;

public final class CombatResolver {
    private final UnitBattleResolver unitBattleResolver;
    private final StructureAttackResolver structureAttackResolver;
    private final CivilianAttackResolver civilianAttackResolver;
    private final CombatForceSelector forceSelector;
    private final OwnerId playerId;

    public CombatResolver(GameState state) {
        this(state, new RandomCombatDiceRoller(state.getRandomSource()), new MilitaryDamageChain());
    }

    public CombatResolver(GameState state, CombatDiceRoller diceRoller, MilitaryDamageChain damageChain) {
        Objects.requireNonNull(state, "state");
        CombatRangeCalculator rangeCalculator = new HexCombatRangeCalculator();
        playerId = state.getPlayerId();
        forceSelector = new CombatForceSelector();
        unitBattleResolver = new UnitBattleResolver(state, rangeCalculator, forceSelector,
                new CombatDiceService(diceRoller), damageChain);
        structureAttackResolver = new StructureAttackResolver(state, rangeCalculator, forceSelector);
        civilianAttackResolver = new CivilianAttackResolver(state, rangeCalculator, forceSelector);
    }

    public CombatResult attackUnits(Hex attackerHex, Hex defenderHex) {
        return attackUnitsFor(playerId, attackerHex, defenderHex);
    }

    public CombatResult attackUnitsFor(OwnerId attackingOwnerId, Hex attackerHex, Hex defenderHex) {
        if (defenderHex != null && forceSelector.selectDefenders(defenderHex).isEmpty()) {
            return civilianAttackResolver.resolveFor(attackingOwnerId, attackerHex, defenderHex);
        }
        return unitBattleResolver.resolveFor(attackingOwnerId, attackerHex, defenderHex);
    }

    public CombatResult attackStructure(Hex attackerHex, Hex defenderHex, CombatTargetType targetType) {
        return structureAttackResolver.resolve(attackerHex, defenderHex, targetType);
    }

    public CombatResult attackStructureFor(OwnerId attackingOwnerId, Hex attackerHex, Hex defenderHex,
                                           CombatTargetType targetType) {
        return structureAttackResolver.resolveFor(attackingOwnerId, attackerHex, defenderHex, targetType);
    }
}
