package controller.production;

import model.buildings.TownHall;
import model.game.GameState;
import model.production.TechnologyTask;
import model.production.UnitTask;
import model.technology.TechnologyType;
import model.units.UnitType;

import java.util.Objects;

/** Validates production requests before they enter a domain queue. */
public final class ProductionController {
    private final GameState state;

    public ProductionController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
    }

    public boolean queueUnit(UnitType unitType) {
        if (unitType == null || state.getActiveUnits().size() >= townHall().getBaseUnitCap()) {
            return false;
        }
        return townHall().getUnitQueue().addTask(new UnitTask(unitType));
    }

    public boolean queueTechnology(TechnologyType technologyType) {
        if (technologyType == null || !townHall().getTechnologyManager().canResearch(technologyType)) {
            return false;
        }
        return townHall().getTechnologyQueue().addTask(new TechnologyTask(technologyType));
    }

    private TownHall townHall() {
        return state.getPlayerTownHall();
    }
}
