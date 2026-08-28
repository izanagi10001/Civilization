package controller.turn;

import model.game.GameState;
import model.economy.TurnResourceLedger;

import java.util.Objects;

public final class TurnContext {
    private final GameState state;
    private final int endingTurn;
    private final TurnResourceLedger resources;

    public TurnContext(GameState state, int endingTurn) {
        this.state = Objects.requireNonNull(state, "state");
        if (endingTurn <= 0) throw new IllegalArgumentException("endingTurn");
        this.endingTurn = endingTurn;
        resources = new TurnResourceLedger(state.getPlayerTownHall().getTreasury());
    }

    public GameState state() {
        return state;
    }

    public int endingTurn() {
        return endingTurn;
    }

    public TurnResourceLedger resources() {
        return resources;
    }

    public int upcomingTurn() {
        return endingTurn + 1;
    }
}
