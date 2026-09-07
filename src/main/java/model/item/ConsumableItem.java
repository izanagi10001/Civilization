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

public final class ConsumableItem implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
    private Instant createdAt;
    private final ConsumableItemType type;

    public ConsumableItem(EntityId id, Instant createdAt, ConsumableItemType type) {
        this.id = Objects.requireNonNull(id, "id");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.type = Objects.requireNonNull(type, "type");
    }

    public static ConsumableItem create(ConsumableItemType type, Instant createdAt) {
        return new ConsumableItem(EntityId.create(), createdAt, type);
    }

    @Override
    public EntityId getId() {
        return id;
    }

    @Override
    public Instant getCreatedAt() {
        return EntityTime.restore(createdAt);
    }

    public ConsumableItemType getType() {
        return type;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
    }
}
