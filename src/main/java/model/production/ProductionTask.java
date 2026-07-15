package model.production;

import model.buildings.TownHall;
import model.map.GameMap;
import model.units.Unit;
import java.util.List;

public abstract class ProductionTask {

    protected String name;
    protected int totalTurns;
    protected int turnsRemaining;

    public ProductionTask(String name, int totalTurns) {
        this.name = name;
        this.totalTurns = totalTurns;
        this.turnsRemaining = totalTurns;
    }

    public void progress() {
        if (turnsRemaining > 0) {
            turnsRemaining--;
        }
    }

    public boolean isFinished() {
        return turnsRemaining <= 0;
    }

    public String getName() {
        return name;
    }

    public int getTurnsRemaining() {
        return turnsRemaining;
    }

    public abstract void onCompletion(TownHall townHall, GameMap gameMap, List<Unit> activeUnits);
}