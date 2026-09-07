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
    public static final int PREPARATION_TURNS = 2;
    private static final int BASE_ACTION_POINTS = 1;

    private final Hex denHex;
    private final int emergenceTurn;
    private int lastProcessedTurn;
    private int lastAttackTurn;
    private int preparedActionPointsTurn;

    public Bear(OwnerId ownerId, Hex denHex, Hex startHex) {
        this(ownerId, denHex, startHex, 0);
    }

    public Bear(OwnerId ownerId, Hex denHex, Hex startHex, int emergenceTurn) {
        super(ownerId, BASE_ACTION_POINTS, 1, startHex, 0, MilitaryUnitKind.BEAR);
        if (emergenceTurn < 0) throw new IllegalArgumentException("emergenceTurn");
        this.denHex = denHex;
        this.emergenceTurn = emergenceTurn;
    }

    public Hex getDenHex() {
        return denHex;
    }

    public int getEmergenceTurn() {
        return emergenceTurn;
    }

    @Override
    public int getMaxActionPoints() {
        return BASE_ACTION_POINTS;
    }

    public int turnsUntilActive(int turn) {
        if (emergenceTurn == 0) return 0;
        return Math.max(0, emergenceTurn + PREPARATION_TURNS - turn);
    }

    public boolean isReadyToAct(int turn) {
        return turnsUntilActive(turn) == 0;
    }

    public boolean beginTurn(int turn) {
        if (!isAlive() || turn <= lastProcessedTurn) return false;
        prepareForCombatTurn(turn);
        lastProcessedTurn = turn;
        return true;
    }

    public boolean canAttackInTurn(int turn) {
        prepareForCombatTurn(turn);
        return isReadyToAct(turn) && isAlive() && turn > lastAttackTurn
                && getActionPoints() >= ATTACK_ACTION_POINT_COST;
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
