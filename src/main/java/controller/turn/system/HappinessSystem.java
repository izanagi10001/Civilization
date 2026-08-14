package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.buildings.Monument;
import model.happiness.HappinessStatus;
import model.notification.GameNotification;
import model.notification.NotificationType;

public final class HappinessSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        var state = context.state();
        HappinessStatus previousStatus = state.getHappiness().getStatus();
        int monuments = (int) state.getGameMap().getAllHexes().stream()
                .map(hex -> hex.getBuilding())
                .filter(Monument.class::isInstance)
                .filter(building -> building.isActive() && state.isPlayerOwned(building))
                .count();
        boolean militaryAtTownHall = state.getPlayerTownHall().getCurrentHex().getUnits().stream()
                .anyMatch(unit -> state.isPlayerOwned(unit) && unit instanceof model.units.MilitaryUnit);
        boolean atMilitaryCap = state.getPlayerMilitaryUnits().size()
                >= state.getPlayerTownHall().getMilitaryUnitCap();
        int balance = monuments * Monument.HAPPINESS_PER_TURN
                + (militaryAtTownHall ? 1 : 0)
                - (atMilitaryCap ? 1 : 0);
        if (!state.getHappiness().applyTurnBalance(context.endingTurn(), balance)) return;
        HappinessStatus currentStatus = state.getHappiness().getStatus();
        if (currentStatus != previousStatus) {
            state.getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                    NotificationType.HAPPINESS_CHANGED,
                    "Empire happiness is now " + state.getHappiness().getScore()
                            + " (" + currentStatus.getDisplayName() + ")."));
        }
    }
}
