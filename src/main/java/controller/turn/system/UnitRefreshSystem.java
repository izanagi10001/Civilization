package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.units.Unit;

public final class UnitRefreshSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        for (Unit unit : context.state().getPlayerUnits()) {
            unit.resetActionPoints();
            unit.decreaseActionPoints(context.state().getHappiness().getStatus().getActionPointPenalty());
        }
    }
}
