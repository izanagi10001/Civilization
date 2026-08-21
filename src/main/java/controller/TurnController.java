package controller;

import controller.turn.TurnContext;
import controller.turn.TurnEventBus;
import controller.turn.TurnEventBusFactory;
import controller.turn.TurnPhase;
import controller.turn.TurnPhaseExecutionException;
import model.game.GameState;

import java.util.Objects;

public final class TurnController {
    private final GameState state;
    private final TurnEventBus eventBus;

    public TurnController(GameState state) {
        this(state, TurnEventBusFactory.createDefault());
    }

    public TurnController(GameState state, TurnEventBus eventBus) {
        this.state = Objects.requireNonNull(state, "state");
        this.eventBus = Objects.requireNonNull(eventBus, "eventBus");
    }

    public void endTurn() {
        TurnContext context = new TurnContext(state, state.getCurrentTurn());
        for (TurnPhase phase : TurnPhase.values()) {
            try {
                eventBus.publish(phase, context);
            } catch (RuntimeException cause) {
                throw new TurnPhaseExecutionException(phase, context.endingTurn(), cause);
            }
        }
    }

    public TurnEventBus getEventBus() {
        return eventBus;
    }
}
