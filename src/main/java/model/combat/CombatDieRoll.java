package model.combat;

import model.units.MilitaryUnitKind;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public record CombatDieRoll(MilitaryUnitKind unitKind, int naturalValue, int modifier, int value)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public CombatDieRoll {
        Objects.requireNonNull(unitKind, "unitKind");
        if (naturalValue < 1 || naturalValue > 6 || modifier < 0 || value < 1 || value > 6) {
            throw new IllegalArgumentException("Invalid combat die roll");
        }
        if (value != Math.min(6, naturalValue + modifier)) {
            throw new IllegalArgumentException("Combat die total does not match its modifier");
        }
    }

    public static CombatDieRoll of(MilitaryUnitKind unitKind, int naturalValue, int modifier) {
        return new CombatDieRoll(unitKind, naturalValue, modifier, Math.min(6, naturalValue + modifier));
    }
}
