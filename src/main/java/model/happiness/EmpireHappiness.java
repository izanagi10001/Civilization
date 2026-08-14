package model.happiness;

import java.io.Serial;
import java.io.Serializable;

public final class EmpireHappiness implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private int score;
    private HappinessStatus status;
    private int lastEvaluatedTurn;

    public EmpireHappiness() {
        status = HappinessStatus.CONTENT;
    }

    public boolean applyTurnBalance(int turn, int balance) {
        if (turn <= 0 || turn <= lastEvaluatedTurn) return false;
        score += balance;
        status = HappinessStatus.fromScore(score);
        lastEvaluatedTurn = turn;
        return true;
    }

    public void adjustInstantly(int amount) {
        score += amount;
        status = HappinessStatus.fromScore(score);
    }

    public int getScore() {
        return score;
    }

    public HappinessStatus getStatus() {
        return status;
    }

    public int getLastEvaluatedTurn() {
        return lastEvaluatedTurn;
    }
}
