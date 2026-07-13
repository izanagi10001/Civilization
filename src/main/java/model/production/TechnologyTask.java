package model.production;

import model.buildings.TownHall;
import model.technology.TechnologyType;

public class TechnologyTask extends ProductionTask {

    private final TechnologyType technologyType;

    public TechnologyTask(TechnologyType technologyType, int totalTurns) {
        super(technologyType.name(), totalTurns);
        this.technologyType = technologyType;
    }

    @Override
    public void onCompletion(TownHall townHall) {
        townHall.getTechnologyManager().unlockTechnology(technologyType);
    }
}