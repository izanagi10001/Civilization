package model.production;

import model.game.GameState;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public abstract class ProductionTask implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    protected final String name;
    protected final int totalTurns;
    protected int turnsRemaining;

    public ProductionTask(String name, int totalTurns) {
        if (totalTurns <= 0) throw new IllegalArgumentException("totalTurns must be positive");
        this.name = Objects.requireNonNull(name, "name");
        this.totalTurns = totalTurns;
        this.turnsRemaining = totalTurns;
    }

    public void progress() {
        if (turnsRemaining > 0) {
            turnsRemaining--;
        }
    }

    public boolean isFinished() {
        return turnsRemaining <= 0;
    }

    public String getName() {
        return name;
    }

    public int getTurnsRemaining() {
        return turnsRemaining;
    }

    /** @return true when the task completed and may be removed from its queue. */
    public abstract boolean onCompletion(GameState state);
}
