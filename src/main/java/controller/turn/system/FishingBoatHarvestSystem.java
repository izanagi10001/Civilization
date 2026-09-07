package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.resources.ResourceType;
import model.units.FishingBoat;

public final class FishingBoatHarvestSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        context.state().getPlayerUnits().stream()
                .filter(FishingBoat.class::isInstance)
                .map(FishingBoat.class::cast)
                .mapToInt(boat -> boat.harvestFish(context.endingTurn()))
                .filter(produced -> produced > 0)
                .forEach(produced -> context.resources().credit(ResourceType.FOOD, produced));
    }
}
