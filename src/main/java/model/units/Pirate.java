package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;

public final class Pirate extends NavalMilitaryUnit {
    @Serial
    private static final long serialVersionUID = 1L;
    private int lastProcessedTurn = Integer.MIN_VALUE;

    public Pirate(OwnerId ownerId, Hex startHex) {
        super(ownerId, 2, 2, startHex, 0, MilitaryUnitKind.PIRATE);
    }

    public boolean beginTurn(int turn) {
        if (lastProcessedTurn == turn) return false;
        lastProcessedTurn = turn;
        resetActionPoints();
        return true;
    }
}
