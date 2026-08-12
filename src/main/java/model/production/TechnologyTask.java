package model.production;

import model.game.GameState;
import model.technology.TechnologyType;

public class TechnologyTask extends ProductionTask {

    private final TechnologyType technologyType;

    public TechnologyTask(TechnologyType technologyType, int totalTurns) {
        super(technologyType.name(), totalTurns);
        this.technologyType = technologyType;
    }

    public TechnologyTask(TechnologyType technologyType) {
        this(technologyType, technologyType.getRequiredTurns());
    }

    @Override
    public boolean onCompletion(GameState state) {
        state.getPlayerTownHall().getTechnologyManager().unlockTechnology(technologyType);
        return true;
    }
}
