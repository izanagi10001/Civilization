package model.trade;

import model.entity.EntityId;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

public final class TradeLedger implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Map<EntityId, Integer> lastTradeTurns = new HashMap<>();

    public boolean canTrade(EntityId targetId, int currentTurn) {
        if (targetId == null || currentTurn <= 0) return false;
        return lastTradeTurns.getOrDefault(targetId, 0) != currentTurn;
    }

    public boolean recordTrade(EntityId targetId, int currentTurn) {
        Objects.requireNonNull(targetId, "targetId");
        if (!canTrade(targetId, currentTurn)) return false;
        lastTradeTurns.put(targetId, currentTurn);
        return true;
    }

    public OptionalInt getLastTradeTurn(EntityId targetId) {
        Integer turn = targetId == null ? null : lastTradeTurns.get(targetId);
        return turn == null ? OptionalInt.empty() : OptionalInt.of(turn);
    }
}
