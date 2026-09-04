package model.map;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.OwnedEntity;
import model.entity.OwnerId;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.Instant;
import java.util.Objects;

public final class Road implements OwnedEntity, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
    private Instant createdAt;
    private final OwnerId ownerId;
    private Hex currentHex;
    private boolean active;

    public Road(OwnerId ownerId) {
        this.id = EntityId.create();
        this.createdAt = EntityTime.now();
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
    public Instant getCreatedAt() {
        return EntityTime.restore(createdAt);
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

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}
