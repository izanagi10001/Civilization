package controller.turn;

import java.io.Serial;

public final class TurnPhaseExecutionException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final TurnPhase phase;
    private final int endingTurn;

    public TurnPhaseExecutionException(TurnPhase phase, int endingTurn, RuntimeException cause) {
        super("Turn " + endingTurn + " failed during phase " + phase, cause);
        this.phase = phase;
        this.endingTurn = endingTurn;
    }

    public TurnPhase getPhase() {
        return phase;
    }

    public int getEndingTurn() {
        return endingTurn;
    }
}
