package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.units.Unit;

import java.util.List;

public final class UnitUpkeepSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        Treasury treasury = context.state().getPlayerTownHall().getTreasury();
        List<Unit> playerUnits = context.state().getPlayerUnits();
        int requiredFood = playerUnits.stream()
                .mapToInt(Unit::getFoodUpkeep)
                .sum();
        int availableFood = treasury.getAmount(ResourceType.FOOD);
        treasury.consumeResource(ResourceType.FOOD, Math.min(availableFood, requiredFood));
        if (availableFood < requiredFood) {
            for (Unit unit : playerUnits) {
                unit.applyStarvationPenalty();
            }
        }
    }
}
