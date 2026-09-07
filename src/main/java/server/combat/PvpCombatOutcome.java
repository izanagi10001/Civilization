package server.combat;

import model.combat.CombatResult;
import model.entity.OwnerId;

import java.util.Objects;

public record PvpCombatOutcome(OwnerId defenderPlayerId, CombatResult result) {
    public PvpCombatOutcome {
        Objects.requireNonNull(defenderPlayerId, "defenderPlayerId");
        Objects.requireNonNull(result, "result");
        if (!result.successful()) throw new IllegalArgumentException("combat outcome must be successful");
    }
}
