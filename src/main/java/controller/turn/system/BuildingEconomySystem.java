package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.buildings.Building;
import model.buildings.ResourceBuilding;
import model.map.Hex;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyManager;

public final class BuildingEconomySystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        Treasury treasury = context.state().getPlayerTownHall().getTreasury();
        TechnologyManager technologies = context.state().getPlayerTownHall().getTechnologyManager();
        for (Hex hex : context.state().getGameMap().getAllHexes()) {
            Building building = hex == null ? null : hex.getBuilding();
            if (context.state().isPlayerOwned(building)) processBuilding(building, treasury, technologies);
        }
    }

    private void processBuilding(Building building, Treasury treasury, TechnologyManager technologies) {
        if (building == null || !building.isActive()) return;
        if (building.getUpkeepCost() > 0
                && !treasury.consumeResource(building.getUpkeepResourceType(), building.getUpkeepCost())) {
            building.handleMissedUpkeep();
            return;
        }
        building.resetMissedUpkeep();
        int produced = produceResources(building, technologies);
        if (produced > 0 && building.getProducedResourceType() != null) {
            treasury.addResource(building.getProducedResourceType(), produced);
        }
    }

    private int produceResources(Building building, TechnologyManager technologies) {
        if (building instanceof ResourceBuilding resourceBuilding && isMine(resourceBuilding)) {
            return resourceBuilding.produceResources(technologies.getMineEfficiencyMultiplier());
        }
        return building.produceResources();
    }

    private boolean isMine(ResourceBuilding building) {
        return building.getProducedResourceType() == ResourceType.STONE
                || building.getProducedResourceType() == ResourceType.IRON;
    }
}
