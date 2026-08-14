package model.map;

import model.entity.EntityId;
import model.entity.OwnedEntity;
import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public final class Road implements OwnedEntity, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
    private final OwnerId ownerId;
    private Hex currentHex;
    private boolean active;

    public Road(OwnerId ownerId) {
        this.id = EntityId.create();
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.active = true;
    }

    public boolean placeOn(Hex target) {
        if (!canPlaceOn(target) || !target.attachRoad(this)) return false;
        currentHex = target;
        return true;
    }

    public void destroy() {
        if (!active) return;
        active = false;
        if (currentHex != null) {
            Hex previousHex = currentHex;
            currentHex = null;
            previousHex.detachRoad(this);
        }
    }

    boolean canPlaceOn(Hex target) {
        return active && currentHex == null && target != null && target.getTerrainType().isBuildableLand();
    }

    @Override
    public EntityId getId() {
        return id;
    }

    @Override
    public OwnerId getOwnerId() {
        return ownerId;
    }

    public Hex getCurrentHex() {
        return currentHex;
    }

    public boolean isActive() {
        return active;
    }
}
