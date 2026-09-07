package model.item;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.OwnedEntity;
import model.entity.OwnerId;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class PlayerItemInventory implements OwnedEntity, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final EntityId id;
    private Instant createdAt;
    private final OwnerId ownerId;
    private LinkedHashMap<EntityId, ConsumableItem> items = new LinkedHashMap<>();

    public PlayerItemInventory(OwnerId ownerId, Instant createdAt) {
        this(EntityId.create(), createdAt, ownerId);
    }

    public PlayerItemInventory(EntityId id, Instant createdAt, OwnerId ownerId) {
        this.id = Objects.requireNonNull(id, "id");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
    }

    public static PlayerItemInventory restoreLegacy(OwnerId ownerId, Instant createdAt) {
        UUID stableId = UUID.nameUUIDFromBytes(
                ("player-item-inventory:" + ownerId).getBytes(StandardCharsets.UTF_8));
        return new PlayerItemInventory(new EntityId(stableId),
                EntityTime.restore(createdAt), ownerId);
    }

    public synchronized void add(ConsumableItem item) {
        ConsumableItem value = Objects.requireNonNull(item, "item");
        if (items.putIfAbsent(value.getId(), value) != null) {
            throw new IllegalStateException("duplicate consumable item identifier");
        }
    }

    public synchronized Optional<ConsumableItem> find(EntityId itemId) {
        return Optional.ofNullable(items.get(Objects.requireNonNull(itemId, "itemId")));
    }

    public synchronized Optional<ConsumableItem> first(ConsumableItemType type) {
        Objects.requireNonNull(type, "type");
        return items().stream().filter(item -> item.getType() == type).findFirst();
    }

    public synchronized boolean remove(EntityId itemId) {
        return items.remove(Objects.requireNonNull(itemId, "itemId")) != null;
    }

    public synchronized int count(ConsumableItemType type) {
        Objects.requireNonNull(type, "type");
        return (int) items.values().stream().filter(item -> item.getType() == type).count();
    }

    public synchronized List<ConsumableItem> items() {
        return items.values().stream()
                .sorted(Comparator.comparing(ConsumableItem::getCreatedAt)
                        .thenComparing(item -> item.getId().toString()))
                .toList();
    }

    public synchronized Map<ConsumableItemType, Integer> counts() {
        LinkedHashMap<ConsumableItemType, Integer> result = new LinkedHashMap<>();
        for (ConsumableItemType type : ConsumableItemType.values()) result.put(type, count(type));
        return Map.copyOf(result);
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

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        createdAt = EntityTime.restore(createdAt);
        if (items == null) items = new LinkedHashMap<>();
    }
}
