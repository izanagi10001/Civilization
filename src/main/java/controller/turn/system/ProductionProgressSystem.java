package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;

public final class ProductionProgressSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        if (context.state().getPlayerTownHall().isOperationalAt(context.endingTurn())) {
            context.state().getPlayerTownHall().progressProduction(context.state());
        }
    }
}
