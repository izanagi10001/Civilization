package model.combat;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record CombatDiceComparison(CombatDieRoll attackerRoll, CombatDieRoll defenderRoll, CombatSide winner)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public CombatDiceComparison {
        Objects.requireNonNull(attackerRoll, "attackerRoll");
        Objects.requireNonNull(defenderRoll, "defenderRoll");
        Objects.requireNonNull(winner, "winner");
    }
}
