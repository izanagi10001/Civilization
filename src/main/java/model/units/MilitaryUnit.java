package model.units;

import model.entity.OwnerId;
import model.map.Hex;

import java.io.Serial;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.Objects;

public abstract class MilitaryUnit extends Unit {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int ATTACK_ACTION_POINT_COST = 1;

    private final MilitaryUnitKind kind;

    protected MilitaryUnit(OwnerId ownerId, int maxActionPoints, int visionRadius, Hex startHex,
                           int foodUpkeep, MilitaryUnitKind kind) {
        super(ownerId, maxActionPoints, visionRadius, null, foodUpkeep, kind.getHitPointCapacity());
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

    public int getRemainingCombatHits() {
        return (int) (((long) getHitPoints() * kind.getCombatHitCapacity()
                + getMaxHitPoints() - 1) / getMaxHitPoints());
    }

    public int applyCombatHit() {
        int hitDamage = (getMaxHitPoints() + kind.getCombatHitCapacity() - 1) / kind.getCombatHitCapacity();
        return applyDamage(hitDamage);
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        restoreHealthScale(kind.getHitPointCapacity());
    }
}
