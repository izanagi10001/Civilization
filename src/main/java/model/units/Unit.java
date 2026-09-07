package model.units;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.OwnedEntity;
import model.entity.OwnerId;
import model.map.Hex;
import model.map.HexUtils;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.Objects;
import model.item.ConsumableItemType;

public abstract class Unit implements OwnedEntity, Serializable {
    @Serial
    private static final long serialVersionUID = 4L;
    private static final int DEFAULT_MAX_HIT_POINTS = 100;

    private final EntityId id;
    private Instant createdAt;
    private final OwnerId ownerId;
    protected int actionPoints;
    protected final int maxActionPoints;
    protected final int foodUpkeep;
    protected Hex currentHex;
    protected boolean isAlive;
    protected final int visionRadius;
    private int maxHitPoints;
    private int hitPoints;
    private ConsumableItemType activeItemEffect;
    private int itemEffectTurn;

    protected Unit(OwnerId ownerId, int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep) {
        this(ownerId, maxActionPoints, visionRadius, startHex, foodUpkeep, DEFAULT_MAX_HIT_POINTS);
    }

    protected Unit(OwnerId ownerId, int maxActionPoints, int visionRadius, Hex startHex, int foodUpkeep,
                   int maxHitPoints) {
        if (maxActionPoints <= 0 || visionRadius < 0 || foodUpkeep < 0) {
            throw new IllegalArgumentException("Invalid unit values");
        }
        if (maxHitPoints <= 0) throw new IllegalArgumentException("maxHitPoints");
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.maxActionPoints = maxActionPoints;
        this.actionPoints = maxActionPoints;
        this.visionRadius = visionRadius;
        this.foodUpkeep = foodUpkeep;
        this.isAlive = true;
        this.maxHitPoints = maxHitPoints;
        this.hitPoints = maxHitPoints;
        if (startHex != null && !placeAt(startHex)) {
            throw new IllegalArgumentException("Start hex cannot accept this unit");
        }
    }

    public boolean move(Hex target, int actionPointCost, Hex[][] map) {
        return move(target, actionPointCost, map, true);
    }

    public boolean move(Hex target, int actionPointCost, Hex[][] map, boolean revealTerrain) {
        if (!canMoveTo(target, actionPointCost) || map == null) return false;
        Hex origin = currentHex;
        if (!origin.removeUnit(this)) return false;
        if (!target.addUnit(this)) {
            origin.addUnit(this);
            return false;
        }
        currentHex = target;
        decreaseActionPoints(actionPointCost);
        if (revealTerrain) HexUtils.revealFogOfWar(currentHex, visionRadius, map);
        return true;
    }

    public boolean placeAt(Hex target) {
        if (!isAlive || currentHex != null || target == null || !target.addUnit(this)) return false;
        currentHex = target;
        return true;
    }

    public boolean relocateByHazard(Hex target) {
        if (!isAlive || currentHex == null || target == null || target == currentHex
                || !target.canAcceptUnit(this)) return false;
        Hex origin = currentHex;
        if (!origin.removeUnit(this)) return false;
        if (!target.addUnit(this)) {
            origin.addUnit(this);
            return false;
        }
        currentHex = target;
        return true;
    }

    public void applyStarvationPenalty() {
        if (isAlive) actionPoints /= 2;
    }

    public void decreaseActionPoints(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        actionPoints = Math.max(0, actionPoints - amount);
    }

    public void resetActionPoints() {
        actionPoints = getMaxActionPoints();
    }

    public boolean canReceiveItemInTurn(int turn) {
        return isAlive && turn > 0 && itemEffectTurn != turn;
    }

    public boolean applyItemEffect(ConsumableItemType type, int turn) {
        if (!canReceiveItemInTurn(turn)) return false;
        activeItemEffect = Objects.requireNonNull(type, "type");
        itemEffectTurn = turn;
        if (type == ConsumableItemType.MOVEMENT) actionPoints = Math.addExact(actionPoints, 2);
        return true;
    }

    public boolean hasItemEffect(ConsumableItemType type, int turn) {
        return activeItemEffect == Objects.requireNonNull(type, "type") && itemEffectTurn == turn;
    }

    public void clearItemEffect(int endingTurn) {
        if (itemEffectTurn != endingTurn) return;
        activeItemEffect = null;
        itemEffectTurn = 0;
        actionPoints = Math.min(actionPoints, getMaxActionPoints());
    }

    public ConsumableItemType getActiveItemEffect() {
        return activeItemEffect;
    }

    public int getItemEffectTurn() {
        return itemEffectTurn;
    }

    public void consume() {
        isAlive = false;
        hitPoints = 0;
        if (currentHex != null) currentHex.removeUnit(this);
        currentHex = null;
    }

    public int applyDamage(int damage) {
        if (damage < 0) throw new IllegalArgumentException("damage");
        if (!isAlive || damage == 0) return 0;
        int appliedDamage = Math.min(hitPoints, damage);
        hitPoints -= appliedDamage;
        if (hitPoints == 0) consume();
        return appliedDamage;
    }

    public int heal(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        if (!isAlive) return 0;
        int previousHitPoints = hitPoints;
        hitPoints = Math.min(maxHitPoints, hitPoints + amount);
        return hitPoints - previousHitPoints;
    }

    @Override
    public EntityId getId() { return id; }
    @Override
    public Instant getCreatedAt() { return EntityTime.restore(createdAt); }
    @Override
    public OwnerId getOwnerId() { return ownerId; }
    public boolean isAlive() { return isAlive; }
    public Hex getCurrentHex() { return currentHex; }
    public int getFoodUpkeep() { return foodUpkeep; }
    public int getMaxActionPoints() { return maxActionPoints; }
    public int getActionPoints() { return actionPoints; }
    public int getVisionRadius() { return visionRadius; }
    public int getHitPoints() { return hitPoints; }
    public int getMaxHitPoints() { return maxHitPoints; }
    public UnitDomain getDomain() { return UnitDomain.LAND; }

    protected final void restoreHealthScale(int restoredMaximum) {
        if (restoredMaximum <= 0) throw new IllegalArgumentException("restoredMaximum");
        if (maxHitPoints == restoredMaximum) return;
        hitPoints = isAlive ? (int) Math.min(restoredMaximum,
                ((long) hitPoints * restoredMaximum + maxHitPoints - 1) / Math.max(1, maxHitPoints)) : 0;
        maxHitPoints = restoredMaximum;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
        int temporaryMaximum = activeItemEffect == ConsumableItemType.MOVEMENT ? getMaxActionPoints() + 2
                : getMaxActionPoints();
        actionPoints = Math.max(0, Math.min(actionPoints, temporaryMaximum));
    }

    private boolean canMoveTo(Hex target, int actionPointCost) {
        return isAlive
                && currentHex != null
                && target != null
                && target != currentHex
                && target.canAcceptUnit(this)
                && actionPointCost > 0
                && actionPoints >= actionPointCost;
    }
}
