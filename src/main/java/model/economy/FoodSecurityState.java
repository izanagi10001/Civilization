package model.economy;

import java.io.Serial;
import java.io.Serializable;

public final class FoodSecurityState implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private boolean starving;
    private int requiredFood;
    private int paidFood;
    private int evaluatedTurn;

    public void recordTurn(int turn, int requiredFood, int paidFood) {
        if (turn <= 0 || requiredFood < 0 || paidFood < 0 || paidFood > requiredFood) {
            throw new IllegalArgumentException("Invalid food security values");
        }
        this.evaluatedTurn = turn;
        this.requiredFood = requiredFood;
        this.paidFood = paidFood;
        this.starving = paidFood < requiredFood;
    }

    public boolean isStarving() {
        return starving;
    }

    public int getRequiredFood() {
        return requiredFood;
    }

    public int getPaidFood() {
        return paidFood;
    }

    public int getFoodDeficit() {
        return requiredFood - paidFood;
    }

    public int getEvaluatedTurn() {
        return evaluatedTurn;
    }
}
