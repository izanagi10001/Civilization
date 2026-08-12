package controller.technology;
import model.buildings.TownHall;
import model.production.TechnologyTask;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;

public class TechnologyController {
    private final TechnologyManager manager;
    public TechnologyController(TechnologyManager manager) { this.manager = manager; }
    public boolean startResearch(TechnologyType t, TownHall th, int r) {
        if (t == null || th == null || !manager.canResearch(t)) return false;
        th.getTechnologyQueue().addTask(new TechnologyTask(t, r));
        return true;
    }
    public TechnologyManager getTechnologyManager() { return manager; }
}