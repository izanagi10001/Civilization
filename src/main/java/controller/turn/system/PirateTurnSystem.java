package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.naval.PirateBehaviorService;

public final class PirateTurnSystem implements TurnEventListener {
    private final PirateBehaviorService behaviorService = new PirateBehaviorService();

    @Override
    public void onTurnEvent(TurnContext context) {
        behaviorService.process(context.state(), context.endingTurn());
    }
}
