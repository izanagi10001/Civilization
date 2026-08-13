package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.buildings.Building;
import model.map.Hex;
import model.resources.Treasury;

public final class BuildingEconomySystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        Treasury treasury = context.state().getPlayerTownHall().getTreasury();
        for (Hex hex : context.state().getGameMap().getAllHexes()) {
            Building building = hex == null ? null : hex.getBuilding();
            if (context.state().isPlayerOwned(building)) processBuilding(building, treasury);
        }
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
