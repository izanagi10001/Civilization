package controller.technology;

import model.buildings.TownHall;
import model.production.TechnologyTask;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;

public class TechnologyController {

    private final TechnologyManager technologyManager;

    public TechnologyController(TechnologyManager technologyManager) {
        this.technologyManager = technologyManager;
    }

    public boolean startResearch(TechnologyType type, TownHall townHall, int requiredTurns) {
        if (type == null || townHall == null) {
            return false;
        }

        if (!technologyManager.canResearch(type)) {
            return false;
        }

        TechnologyTask task = new TechnologyTask(type, requiredTurns);
        townHall.getTechnologyQueue().addTask(task);

        return true;
    }

    public TechnologyManager getTechnologyManager() {
        return technologyManager;
    }
}