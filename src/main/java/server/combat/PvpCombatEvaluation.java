package server.combat;

import model.combat.CombatTargetType;
import model.entity.OwnerId;
import model.map.Hex;
import server.validation.ActionRejection;

import java.util.Objects;
import java.util.Optional;

public record PvpCombatEvaluation(
        Optional<ActionRejection> rejection,
        Hex attackerHex,
        Hex defenderHex,
        CombatTargetType targetType,
        OwnerId defenderPlayerId
) {
    public PvpCombatEvaluation {
        rejection = Objects.requireNonNull(rejection, "rejection");
        Objects.requireNonNull(targetType, "targetType");
        if (rejection.isEmpty()) {
            Objects.requireNonNull(attackerHex, "attackerHex");
            Objects.requireNonNull(defenderHex, "defenderHex");
            Objects.requireNonNull(defenderPlayerId, "defenderPlayerId");
            if (targetType == CombatTargetType.NONE) {
                throw new IllegalArgumentException("successful evaluation requires a target");
            }
        }
    }

    public static PvpCombatEvaluation accepted(
            Hex attackerHex,
            Hex defenderHex,
            CombatTargetType targetType,
            OwnerId defenderPlayerId
    ) {
        return new PvpCombatEvaluation(Optional.empty(), attackerHex, defenderHex,
                targetType, defenderPlayerId);
    }

    public static PvpCombatEvaluation rejected(ActionRejection rejection) {
        return new PvpCombatEvaluation(Optional.of(Objects.requireNonNull(rejection, "rejection")),
                null, null, CombatTargetType.NONE, null);
    }

    public boolean allowed() {
        return rejection.isEmpty();
    }
}
