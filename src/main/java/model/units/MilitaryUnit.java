package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;
import java.util.Objects;

public abstract class MilitaryUnit extends Unit {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int ATTACK_ACTION_POINT_COST = 1;

    private final MilitaryUnitKind kind;

    protected MilitaryUnit(OwnerId ownerId, int maxActionPoints, int visionRadius, Hex startHex,
                           int foodUpkeep, int maxHitPoints, MilitaryUnitKind kind) {
        super(ownerId, maxActionPoints, visionRadius, null, foodUpkeep, maxHitPoints);
        this.kind = Objects.requireNonNull(kind, "kind");
        if (startHex != null && !placeAt(startHex)) {
            throw new IllegalArgumentException("Start hex cannot accept this military unit");
        }
    }

    public boolean canAttackAtDistance(int distance) {
        return isAlive() && getActionPoints() >= ATTACK_ACTION_POINT_COST
                && distance > 0 && distance <= kind.getAttackRange();
    }

    public boolean consumeAttackAction() {
        if (!isAlive() || getActionPoints() < ATTACK_ACTION_POINT_COST) return false;
        decreaseActionPoints(ATTACK_ACTION_POINT_COST);
        return true;
    }

    public MilitaryUnitKind getKind() {
        return kind;
    }
}
