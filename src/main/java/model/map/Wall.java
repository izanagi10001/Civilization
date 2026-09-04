package model.map;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.OwnedEntity;
import model.entity.OwnerId;
import model.combat.CombatStructure;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.Objects;

public final class Wall implements OwnedEntity, CombatStructure, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int DEFAULT_MAX_HIT_POINTS = 100;
    public static final int DEFENSE_BONUS = 2;

    private final EntityId id;
    private Instant createdAt;
    private final OwnerId ownerId;
    private final int maxHitPoints;
    private int hitPoints;
    private HexEdge currentEdge;
    private Hex protectedHex;
    private boolean active;

    public Wall(OwnerId ownerId) {
        this(ownerId, DEFAULT_MAX_HIT_POINTS);
    }

    public Wall(OwnerId ownerId, int maxHitPoints) {
        if (maxHitPoints <= 0) throw new IllegalArgumentException("maxHitPoints");
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.maxHitPoints = maxHitPoints;
        this.hitPoints = maxHitPoints;
        this.active = true;
    }

    public boolean placeOn(HexEdge targetEdge, Hex targetProtectedHex) {
        if (!canPlaceOn(targetEdge, targetProtectedHex)
                || !targetEdge.attachWall(this, targetProtectedHex)) {
            return false;
        }
        currentEdge = targetEdge;
        protectedHex = targetProtectedHex;
        return true;
    }

    @Override
    public int applyDamage(int damage) {
        if (damage < 0) throw new IllegalArgumentException("damage");
        if (!active || damage == 0) return 0;
        int previousHitPoints = hitPoints;
        hitPoints = Math.max(0, hitPoints - damage);
        if (hitPoints == 0) destroy();
        return previousHitPoints - hitPoints;
    }

    @Override
    public int applySiegeDamage(int damage) {
        return applyDamage(damage);
    }

    public void destroy() {
        if (!active) return;
        active = false;
        hitPoints = 0;
        if (currentEdge != null) {
            HexEdge previousEdge = currentEdge;
            currentEdge = null;
            protectedHex = null;
            previousEdge.detachWall(this);
        }
    }

    boolean canPlaceOn(HexEdge targetEdge, Hex targetProtectedHex) {
        return active
                && currentEdge == null
                && targetEdge != null
                && targetEdge.contains(targetProtectedHex)
                && targetEdge.getFirstHex().getTerrainType().isBuildableLand()
                && targetEdge.getSecondHex().getTerrainType().isBuildableLand();
    }

    public boolean protects(Hex hex, OwnerId defenderOwnerId) {
        return active && protectedHex == hex && isOwnedBy(defenderOwnerId);
    }

    @Override
    public EntityId getId() {
        return id;
    }

    @Override
    public Instant getCreatedAt() {
        return EntityTime.restore(createdAt);
    }

    @Override
    public OwnerId getOwnerId() {
        return ownerId;
    }

    public int getMaxHitPoints() {
        return maxHitPoints;
    }

    public int getHitPoints() {
        return hitPoints;
    }

    public HexEdge getCurrentEdge() {
        return currentEdge;
    }

    public Hex getProtectedHex() {
        return protectedHex;
    }

    public boolean isActive() {
        return active;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}
