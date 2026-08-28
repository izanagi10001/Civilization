package model.combat;

import model.entity.OwnerId;
import model.game.GameState;
import model.map.Hex;
import model.map.HexEdge;
import model.units.MilitaryUnit;
import model.units.Unit;

import java.util.List;
import java.util.Objects;

public final class CivilianAttackResolver {
    private final GameState state;
    private final CombatRangeCalculator rangeCalculator;
    private final CombatForceSelector forceSelector;

    public CivilianAttackResolver(GameState state, CombatRangeCalculator rangeCalculator,
                                  CombatForceSelector forceSelector) {
        this.state = Objects.requireNonNull(state, "state");
        this.rangeCalculator = Objects.requireNonNull(rangeCalculator, "rangeCalculator");
        this.forceSelector = Objects.requireNonNull(forceSelector, "forceSelector");
    }

    public CombatResult resolveFor(OwnerId ownerId, Hex attackerHex, Hex defenderHex) {
        if (ownerId == null) return CombatResult.rejected("An attacking owner is required");
        int distance = rangeCalculator.distance(state.getGameMap(), attackerHex, defenderHex);
        if (distance < 1 || distance > 2) return CombatResult.rejected("Target must be one or two hexes away");
        List<MilitaryUnit> attackers = forceSelector.selectAttackers(attackerHex, distance).stream()
                .filter(unit -> unit.getKind().rollsWhenAttackingUnits()).toList();
        if (attackers.isEmpty()) return CombatResult.rejected("No military unit has AP and range for this attack");
        if (attackers.stream().anyMatch(unit -> !unit.isOwnedBy(ownerId))) {
            return CombatResult.rejected("All attacking units must share the attacking owner");
        }
        if (!forceSelector.selectDefenders(defenderHex).isEmpty()) {
            return CombatResult.rejected("Defending military units must be defeated first");
        }
        Unit target = defenderHex.getUnits().stream().filter(Unit::isAlive).findFirst().orElse(null);
        if (target == null) return CombatResult.rejected("The target has no defending units");
        if (target.isOwnedBy(ownerId)) return CombatResult.rejected("Friendly units cannot be attacked");
        if (defenderHex.getBuilding() != null && defenderHex.getBuilding().isActive()) {
            return CombatResult.rejected("The protecting building must be destroyed before attacking civilians");
        }
        boolean protectedByWall = state.getGameMap().getEdge(attackerHex, defenderHex).flatMap(HexEdge::getWall)
                .filter(wall -> wall.isActive() && wall.getProtectedHex() == defenderHex).isPresent();
        if (protectedByWall) return CombatResult.rejected("The protecting wall must be destroyed first");
        if (ownerId.equals(state.getPlayerId())) CombatDiplomacy.declareWar(state, List.of(target));
        attackers.forEach(MilitaryUnit::consumeAttackAction);
        int damage = target.applyDamage(attackers.stream().mapToInt(unit -> unit.getKind().getCivilianDamage()).sum());
        state.purgeDeadUnits();
        return new CombatResult(true, "Civilian took " + damage + " HP damage", CombatTargetType.CIVILIAN, distance,
                List.of(), List.of(), List.of(), 0, damage, 0,
                target.isAlive() ? List.of() : List.of(target.getId()), false);
    }
}
