package model.combat;

import model.game.GameState;
import model.map.Hex;
import model.map.HexEdge;
import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class StructureAttackResolver {
    private final GameState state;
    private final CombatRangeCalculator rangeCalculator;
    private final CombatForceSelector forceSelector;

    public StructureAttackResolver(GameState state, CombatRangeCalculator rangeCalculator,
                                   CombatForceSelector forceSelector) {
        this.state = Objects.requireNonNull(state, "state");
        this.rangeCalculator = Objects.requireNonNull(rangeCalculator, "rangeCalculator");
        this.forceSelector = Objects.requireNonNull(forceSelector, "forceSelector");
    }

    public CombatResult resolve(Hex attackerHex, Hex defenderHex, CombatTargetType targetType) {
        int distance = rangeCalculator.distance(state.getGameMap(), attackerHex, defenderHex);
        if (distance < 1 || distance > 2) return CombatResult.rejected("Target must be one or two hexes away");
        if (targetType != CombatTargetType.WALL && targetType != CombatTargetType.BUILDING) {
            return CombatResult.rejected("A wall or building must be selected");
        }
        List<MilitaryUnit> attackers = forceSelector.selectAttackers(attackerHex, distance);
        if (attackers.isEmpty()) return CombatResult.rejected("No military unit can reach this target");
        if (attackers.stream().anyMatch(unit -> !state.isPlayerOwned(unit))) {
            return CombatResult.rejected("Only player-owned units can attack");
        }
        CombatStructure structure = findStructure(attackerHex, defenderHex, targetType, distance).orElse(null);
        if (structure == null || !structure.isActive()) return CombatResult.rejected("Selected structure is unavailable");
        if (state.isPlayerOwned(structure)) return CombatResult.rejected("Friendly structures cannot be attacked");
        if (targetType == CombatTargetType.BUILDING && !forceSelector.selectDefenders(defenderHex).isEmpty()) {
            return CombatResult.rejected("Defending military units must be defeated first");
        }
        if (targetType == CombatTargetType.BUILDING && distance == 1
                && state.getGameMap().getEdge(attackerHex, defenderHex)
                .flatMap(HexEdge::getWall)
                .filter(wall -> wall.isActive() && wall.getProtectedHex() == defenderHex)
                .isPresent()) {
            return CombatResult.rejected("The protecting wall must be destroyed first");
        }

        attackers.forEach(MilitaryUnit::consumeAttackAction);
        int regularDamage = attackers.stream()
                .filter(unit -> unit.getKind() != MilitaryUnitKind.CATAPULT)
                .mapToInt(unit -> unit.getKind().getStructureDamage())
                .sum();
        int siegeDamage = attackers.stream()
                .filter(unit -> unit.getKind() == MilitaryUnitKind.CATAPULT)
                .mapToInt(unit -> unit.getKind().getStructureDamage())
                .sum();
        int damage = structure.applyDamage(regularDamage);
        if (structure.isActive()) damage += structure.applySiegeDamage(siegeDamage);
        return new CombatResult(true, "Structure attack resolved", targetType, distance,
                List.of(), List.of(), List.of(), 0, 0, damage, List.of(), !structure.isActive());
    }

    private Optional<CombatStructure> findStructure(Hex attackerHex, Hex defenderHex,
                                                    CombatTargetType targetType, int distance) {
        if (targetType == CombatTargetType.BUILDING) {
            return Optional.ofNullable(defenderHex == null ? null : defenderHex.getBuilding())
                    .map(CombatStructure.class::cast);
        }
        if (distance != 1) return Optional.empty();
        return state.getGameMap().getEdge(attackerHex, defenderHex)
                .flatMap(HexEdge::getWall)
                .filter(wall -> wall.getProtectedHex() == defenderHex)
                .map(CombatStructure.class::cast);
    }
}
