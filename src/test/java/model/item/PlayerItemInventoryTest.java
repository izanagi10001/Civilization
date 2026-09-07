package model.item;

import model.entity.EntityId;
import model.entity.EntityTime;
import model.entity.OwnerId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerItemInventoryTest {
    private static final Instant NOW = Instant.parse("2026-09-06T12:00:00Z");

    @Test
    void inventoryRetainsIndividualIdentitiesAndReturnsStableImmutableSnapshots() {
        OwnerId owner = OwnerId.create();
        PlayerItemInventory inventory = new PlayerItemInventory(owner, NOW);
        ConsumableItem later = ConsumableItem.create(ConsumableItemType.MOVEMENT, NOW.plusSeconds(1));
        ConsumableItem first = item("00000000-0000-0000-0000-000000000001", NOW);
        ConsumableItem second = item("00000000-0000-0000-0000-000000000002", NOW);
        inventory.add(later);
        inventory.add(second);
        inventory.add(first);

        List<ConsumableItem> snapshot = inventory.items();
        Map<ConsumableItemType, Integer> counts = inventory.counts();

        assertEquals(List.of(first, second, later), snapshot);
        assertEquals(owner, inventory.getOwnerId());
        assertEquals(NOW, inventory.getCreatedAt());
        assertSame(first, inventory.first(ConsumableItemType.MOVEMENT).orElseThrow());
        assertEquals(3, counts.get(ConsumableItemType.MOVEMENT));
        assertEquals(0, counts.get(ConsumableItemType.COMBAT));
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertThrows(UnsupportedOperationException.class,
                () -> counts.put(ConsumableItemType.MOVEMENT, 99));

        assertTrue(inventory.remove(first.getId()));
        assertEquals(3, snapshot.size());
        assertEquals(3, counts.get(ConsumableItemType.MOVEMENT));
        assertEquals(2, inventory.count(ConsumableItemType.MOVEMENT));
        assertSame(second, inventory.first(ConsumableItemType.MOVEMENT).orElseThrow());
        assertFalse(inventory.remove(first.getId()));
        assertTrue(inventory.find(first.getId()).isEmpty());
    }

    @Test
    void duplicateIdentifierCannotReplaceAnOwnedItemWithADifferentType() {
        PlayerItemInventory inventory = new PlayerItemInventory(OwnerId.create(), NOW);
        ConsumableItem original = ConsumableItem.create(ConsumableItemType.COMBAT, NOW);
        ConsumableItem duplicate = new ConsumableItem(original.getId(), NOW.plusSeconds(1),
                ConsumableItemType.TELEPORT);
        inventory.add(original);

        assertThrows(IllegalStateException.class, () -> inventory.add(duplicate));

        assertEquals(List.of(original), inventory.items());
        assertSame(original, inventory.find(original.getId()).orElseThrow());
        assertEquals(1, inventory.count(ConsumableItemType.COMBAT));
        assertEquals(0, inventory.count(ConsumableItemType.TELEPORT));
    }

    @Test
    void legacyInventoryIdentityIsDeterministicAndScopedToItsOwner() {
        OwnerId owner = OwnerId.create();
        PlayerItemInventory firstLoad = PlayerItemInventory.restoreLegacy(owner, null);
        PlayerItemInventory secondLoad = PlayerItemInventory.restoreLegacy(owner, null);
        PlayerItemInventory otherOwner = PlayerItemInventory.restoreLegacy(OwnerId.create(), null);

        assertEquals(firstLoad.getId(), secondLoad.getId());
        assertNotEquals(firstLoad.getId(), otherOwner.getId());
        assertEquals(EntityTime.LEGACY_CREATION_TIME, firstLoad.getCreatedAt());
        assertEquals(owner, firstLoad.getOwnerId());
        assertTrue(firstLoad.items().isEmpty());
        assertEquals(NOW, PlayerItemInventory.restoreLegacy(owner, NOW).getCreatedAt());
    }

    @Test
    void nullIdentityAndInvalidOrdersAreRejectedBeforeEnteringInventory() {
        PlayerItemInventory inventory = new PlayerItemInventory(OwnerId.create(), NOW);

        assertThrows(NullPointerException.class, () -> inventory.add(null));
        assertThrows(NullPointerException.class, () -> inventory.find(null));
        assertThrows(NullPointerException.class, () -> inventory.remove(null));
        assertThrows(NullPointerException.class, () -> inventory.count(null));
        assertThrows(NullPointerException.class, () -> inventory.first(null));
        assertThrows(NullPointerException.class,
                () -> new ConsumableItem(null, NOW, ConsumableItemType.COMBAT));
        assertThrows(NullPointerException.class,
                () -> ConsumableItem.create(ConsumableItemType.COMBAT, null));
        assertThrows(NullPointerException.class, () -> ConsumableItem.create(null, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> new ItemProductionOrder(EntityId.create(), NOW, ConsumableItemType.COMBAT, -1));
        assertThrows(IllegalArgumentException.class,
                () -> new ItemProductionOrder(EntityId.create(), NOW, ConsumableItemType.COMBAT, 2));
        assertTrue(inventory.items().isEmpty());
    }

    private static ConsumableItem item(String id, Instant createdAt) {
        return new ConsumableItem(EntityId.parse(id), createdAt, ConsumableItemType.MOVEMENT);
    }
}
