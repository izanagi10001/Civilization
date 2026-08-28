package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Bear extends MilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int ATTACK_DAMAGE = 35;

    private final Hex denHex;
    private int lastProcessedTurn;
    private int lastAttackTurn;

    public Bear(OwnerId ownerId, Hex denHex, Hex startHex) {
        super(ownerId, 2, 1, startHex, 0, MilitaryUnitKind.BEAR);
        this.denHex = denHex;
    }

    public Hex getDenHex() {
        return denHex;
    }

    public boolean beginTurn(int turn) {
        if (!isAlive() || turn <= lastProcessedTurn) return false;
        lastProcessedTurn = turn;
        resetActionPoints();
        return true;
    }

    public boolean consumeAttackInTurn(int turn) {
        if (turn <= lastAttackTurn || !consumeAttackAction()) return false;
        lastAttackTurn = turn;
        return true;
    }
}
