package model.production;

import model.buildings.TownHall;
import model.map.GameMap;
import model.technology.TechnologyType;
import model.units.Unit;
import java.util.List;

public class TechnologyTask extends ProductionTask {

    private final TechnologyType technologyType;

    public TechnologyTask(TechnologyType technologyType, int totalTurns) {
        super(technologyType.name(), totalTurns);
        this.technologyType = technologyType;
    }

    @Override
    public void onCompletion(TownHall townHall, GameMap gameMap, List<Unit> activeUnits) {
        townHall.getTechnologyManager().unlockTechnology(technologyType);
    }
}