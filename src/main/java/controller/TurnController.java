package controller;
import model.buildings.Building;
import model.buildings.TownHall;
import model.game.GameState;
import model.map.Hex;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.units.Unit;
import java.util.List;

public class TurnController {
    private final GameState state;

    public TurnController(GameState state) {
        this.state = state;
    }

    public void endTurn() {
        state.purgeDeadUnits();
        List<Unit> units = state.getActiveUnits();
        TownHall townHall = state.getPlayerTownHall();
        Treasury treasury = townHall.getTreasury();

        for (Unit u : units) u.resetActionPoints();

        for (Hex hex : state.getGameMap().getAllHexes()) {
            processBuilding(hex.getBuilding(), treasury);
        }

        townHall.progressProduction(state);

        int requiredFood = state.getActiveUnits().stream().mapToInt(Unit::getFoodUpkeep).sum();
        int availableFood = treasury.getAmount(ResourceType.FOOD);
        treasury.consumeResource(ResourceType.FOOD, Math.min(availableFood, requiredFood));
        if (availableFood < requiredFood) {
            for (Unit u : units) u.applyStarvationPenalty();
        }

        state.purgeDeadUnits();
        state.advanceTurn();
    }

    private void processBuilding(Building building, Treasury treasury) {
        if (building == null || !building.isActive()) return;

        if (building.getUpkeepCost() > 0
                && !treasury.consumeResource(building.getUpkeepResourceType(), building.getUpkeepCost())) {
            building.handleMissedUpkeep();
            return;
        }

        building.resetMissedUpkeep();
        int produced = building.produceResources();
        if (produced > 0 && building.getProducedResourceType() != null) {
            treasury.addResource(building.getProducedResourceType(), produced);
        }
    }
}
