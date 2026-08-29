package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;
import java.io.IOException;
import java.io.ObjectInputStream;

public final class Bear extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int ATTACK_DAMAGE = 35;

    private final Hex denHex;
    private int lastProcessedTurn;
    private int lastAttackTurn;
    private int preparedActionPointsTurn;

    public Bear(OwnerId ownerId, Hex denHex, Hex startHex) {
        super(ownerId, 2, 1, startHex, 0, MilitaryUnitKind.BEAR);
        this.denHex = denHex;
    }

    public Hex getDenHex() {
        return denHex;
    }

    public boolean beginTurn(int turn) {
        if (!isAlive() || turn <= lastProcessedTurn) return false;
        prepareForCombatTurn(turn);
        lastProcessedTurn = turn;
        return true;
    }

    public boolean canAttackInTurn(int turn) {
        prepareForCombatTurn(turn);
        return isAlive() && turn > lastAttackTurn && getActionPoints() >= ATTACK_ACTION_POINT_COST;
    }

    public boolean consumeAttackInTurn(int turn) {
        if (!canAttackInTurn(turn) || !consumeAttackAction()) return false;
        lastAttackTurn = turn;
        return true;
    }

    public void prepareForCombatTurn(int turn) {
        if (turn <= 0) throw new IllegalArgumentException("turn");
        if (turn <= preparedActionPointsTurn) return;
        if (preparedActionPointsTurn > 0) resetActionPoints();
        preparedActionPointsTurn = turn;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (preparedActionPointsTurn == 0) {
            preparedActionPointsTurn = Math.max(lastProcessedTurn, lastAttackTurn);
        }
    }
}
