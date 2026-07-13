package model.production;

import model.buildings.TownHall;
import model.units.*;

public class UnitTask extends ProductionTask {

    private final UnitType unitType;

    public UnitTask(UnitType unitType, int totalTurns) {
        super(unitType.name(), totalTurns);
        this.unitType = unitType;
    }

    @Override
    public void onCompletion(TownHall townHall) {
        Unit newUnit = null;

        switch (unitType) {
            case WORKER:
                newUnit = new Worker(townHall.getCurrentHex());
                break;
            case BUILDER:
                newUnit = new Builder(townHall.getCurrentHex());
                break;
            case EXPLORER:
                newUnit = new Explorer(townHall.getCurrentHex());
                break;
            case BORDER_EXPANDER:
                newUnit = new BorderExpander(townHall.getCurrentHex());
                break;
        }

        if (newUnit != null && townHall.getCurrentHex() != null) {

        }
    }

    public UnitType getUnitType() {
        return unitType;
    }
}