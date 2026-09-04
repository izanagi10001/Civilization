package model.production;

import model.units.UnitProductionSite;
import model.units.UnitType;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public final class DockProductionOrder implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final UnitType unitType;
    private int turnsRemaining;

    public DockProductionOrder(UnitType unitType) {
        this.unitType = Objects.requireNonNull(unitType, "unitType");
        if (unitType.getProductionSite() != UnitProductionSite.DOCK) {
            throw new IllegalArgumentException("Only naval units can enter a Dock production order");
        }
        turnsRemaining = unitType.getRequiredTurns();
    }

    public void progressTurn() {
        if (turnsRemaining > 0) turnsRemaining--;
    }

    public UnitType getUnitType() {
        return unitType;
    }

    public int getTurnsRemaining() {
        return turnsRemaining;
    }

    public int getTotalTurns() {
        return unitType.getRequiredTurns();
    }

    public boolean isReady() {
        return turnsRemaining == 0;
    }
}
