package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;

public final class DeadUnitCleanupSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        context.state().purgeDeadUnits();
    }
}
