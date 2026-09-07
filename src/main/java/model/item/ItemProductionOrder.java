package model.item;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.Identifiable;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

public final class ItemProductionOrder implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final int REQUIRED_TURNS = 1;

    private final EntityId id;
    private Instant createdAt;
    private final ConsumableItemType itemType;
    private int turnsRemaining;

    public ItemProductionOrder(ConsumableItemType itemType, Instant createdAt) {
        this(EntityId.create(), createdAt, itemType, REQUIRED_TURNS);
    }

    public ItemProductionOrder(
            EntityId id,
            Instant createdAt,
            ConsumableItemType itemType,
            int turnsRemaining
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.itemType = Objects.requireNonNull(itemType, "itemType");
        if (turnsRemaining < 0 || turnsRemaining > REQUIRED_TURNS) {
            throw new IllegalArgumentException("turnsRemaining");
        }
        this.turnsRemaining = turnsRemaining;
    }

    boolean progressTurn() {
        if (turnsRemaining == 0) return false;
        turnsRemaining--;
        return turnsRemaining == 0;
    }

    @Override
    public EntityId getId() {
        return id;
    }

    @Override
    public Instant getCreatedAt() {
        return EntityTime.restore(createdAt);
    }

    public ConsumableItemType getItemType() {
        return itemType;
    }

    public int getTurnsRemaining() {
        return turnsRemaining;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}
