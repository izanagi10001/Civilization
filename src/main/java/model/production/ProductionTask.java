package model.production;

import model.buildings.TownHall;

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

    public abstract void onCompletion(TownHall townHall);
}