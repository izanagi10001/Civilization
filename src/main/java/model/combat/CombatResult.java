package model.combat;

import model.entity.EntityId;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

public record CombatResult(
        boolean successful,
        String message,
        CombatTargetType targetType,
        int distance,
        List<CombatDieRoll> attackerRolls,
        List<CombatDieRoll> defenderRolls,
        List<CombatDiceComparison> comparisons,
        int attackerHitsTaken,
        int defenderHitsTaken,
        int structureDamage,
        List<EntityId> defeatedUnitIds,
        boolean structureDestroyed
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public CombatResult {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(targetType, "targetType");
        attackerRolls = List.copyOf(attackerRolls);
        defenderRolls = List.copyOf(defenderRolls);
        comparisons = List.copyOf(comparisons);
        defeatedUnitIds = List.copyOf(defeatedUnitIds);
        if (distance < 0 || attackerHitsTaken < 0 || defenderHitsTaken < 0 || structureDamage < 0) {
            throw new IllegalArgumentException("Combat result values cannot be negative");
        }
    }

    public static CombatResult rejected(String message) {
        return new CombatResult(false, message, CombatTargetType.NONE, 0,
                List.of(), List.of(), List.of(), 0, 0, 0, List.of(), false);
    }
}
