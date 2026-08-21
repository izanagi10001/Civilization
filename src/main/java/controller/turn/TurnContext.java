package controller.turn;

import model.game.GameState;

import java.util.Objects;

public record TurnContext(GameState state, int endingTurn) {
    public TurnContext {
        Objects.requireNonNull(state, "state");
        if (endingTurn <= 0) throw new IllegalArgumentException("endingTurn");
    }

    public int upcomingTurn() {
        return endingTurn + 1;
    }
}
