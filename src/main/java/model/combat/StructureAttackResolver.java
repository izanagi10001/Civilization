package model.combat;

import model.game.GameState;
import model.map.Hex;
import model.map.HexEdge;
import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import model.tribe.Tribe;
import model.tribe.TribeCamp;
import model.tribe.relation.TribeRelationStatus;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.entity.OwnerId;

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
        return resolveFor(state.getPlayerId(), attackerHex, defenderHex, targetType);
    }

    public CombatResult resolveFor(OwnerId attackingOwnerId, Hex attackerHex, Hex defenderHex,
                                   CombatTargetType targetType) {
        if (attackingOwnerId == null) return CombatResult.rejected("An attacking owner is required");
        int distance = rangeCalculator.distance(state.getGameMap(), attackerHex, defenderHex);
        if (distance < 1 || distance > 2) return CombatResult.rejected("Target must be one or two hexes away");
        if (targetType != CombatTargetType.WALL && targetType != CombatTargetType.BUILDING) {
            return CombatResult.rejected("A wall or building must be selected");
        }
        List<MilitaryUnit> attackers = forceSelector.selectAttackers(attackerHex, distance);
        if (attackers.isEmpty()) return CombatResult.rejected("No military unit can reach this target");
        if (attackers.stream().anyMatch(unit -> !unit.isOwnedBy(attackingOwnerId))) {
            return CombatResult.rejected("All attacking units must share the attacking owner");
        }
        CombatStructure structure = findStructure(attackerHex, defenderHex, targetType, distance).orElse(null);
        if (structure == null || !structure.isActive()) return CombatResult.rejected("Selected structure is unavailable");
        if (structure.isOwnedBy(attackingOwnerId)) return CombatResult.rejected("Friendly structures cannot be attacked");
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

        Tribe attackedTribe = structure instanceof TribeCamp tribeCamp
                ? state.findTribeByCamp(tribeCamp).orElse(null)
                : null;
        if (attackedTribe != null && state.getUnitsOwnedBy(attackedTribe.getOwnerId()).stream()
                .filter(MilitaryUnit.class::isInstance)
                .anyMatch(unit -> model.map.HexUtils.distance(state.getGameMap(),
                        attackedTribe.getCampHex(), unit.getCurrentHex()) <= 1)) {
            return CombatResult.rejected("Tribe guardians around the camp must be defeated first");
        }
        if (attackingOwnerId.equals(state.getPlayerId()) && attackedTribe != null
                && attackedTribe.getRelationStatus() != TribeRelationStatus.ENEMY) {
            attackedTribe.declareWar();
            state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                    NotificationType.WAR_DECLARED, "War began with " + attackedTribe.getName() + "."));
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
        if (!structure.isActive() && attackedTribe != null) new TribeDefeatService().defeat(state, attackedTribe);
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
