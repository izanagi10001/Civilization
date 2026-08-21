package model.production;

import model.buildings.TownHallLevel;
import model.technology.TechnologyType;
import model.units.UnitType;

public final class ProductionCommandFactory {
    public ProductionCommand createUnitCommand(UnitType unitType) {
        return new UnitProductionCommand(unitType);
    }

    public ProductionCommand createTechnologyCommand(TechnologyType technologyType) {
        return new ResearchTechnologyCommand(technologyType);
    }

    public ProductionCommand createUpgradeCommand(TownHallLevel targetLevel) {
        return new UpgradeTownHallCommand(targetLevel);
    }
}
