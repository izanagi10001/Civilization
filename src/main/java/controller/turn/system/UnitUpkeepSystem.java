package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.units.Unit;
import model.notification.GameNotification;
import model.notification.NotificationType;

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
        int paidFood = Math.min(availableFood, requiredFood);
        boolean wasStarving = context.state().getFoodSecurityState().isStarving();
        treasury.consumeResource(ResourceType.FOOD, paidFood);
        context.state().getFoodSecurityState().recordTurn(context.endingTurn(), requiredFood, paidFood);
        if (paidFood < requiredFood) {
            for (Unit unit : playerUnits) {
                unit.applyStarvationPenalty();
            }
        }
        boolean starving = context.state().getFoodSecurityState().isStarving();
        if (starving != wasStarving) {
            String message = starving
                    ? "Starvation started: " + context.state().getFoodSecurityState().getFoodDeficit()
                    + " Food was missing. Player unit Action Points were halved."
                    : "Starvation ended: the full unit Food upkeep was paid.";
            context.state().getNotificationCenter().publish(new GameNotification(
                    context.endingTurn(), NotificationType.RESOURCE_CRISIS, message));
        }
    }
}
