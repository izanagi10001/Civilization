package server.game;

import model.entity.EntityTime;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.item.PlayerItemInventory;
import org.junit.jupiter.api.Test;
import server.persistence.MatchSaveCodec;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemInventoryPersistenceTest {
    @Test
    void onlineSavePreservesPerPlayerInventoryOwnershipAndIndividualItemIdentities() {
        AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        MatchPlayer first = state.players().get(0);
        MatchPlayer second = state.players().get(1);
        ConsumableItem item = ConsumableItem.create(ConsumableItemType.TELEPORT, MatchTestFactory.NOW);
        first.itemInventory().add(item);

        AuthoritativeMatchState restored = roundTrip(state);
        PlayerItemInventory inventory = restored.requirePlayer(first.playerId()).itemInventory();
        ConsumableItem restoredItem = inventory.find(item.getId()).orElseThrow();

        assertEquals(first.itemInventory().getId(), inventory.getId());
        assertEquals(first.createdAt(), inventory.getCreatedAt());
        assertEquals(first.playerId(), inventory.getOwnerId());
        assertEquals(item.getId(), restoredItem.getId());
        assertEquals(item.getCreatedAt(), restoredItem.getCreatedAt());
        assertEquals(item.getType(), restoredItem.getType());
        assertTrue(restored.requirePlayer(second.playerId()).itemInventory().items().isEmpty());
        assertNotEquals(inventory.getId(), restored.requirePlayer(second.playerId()).itemInventory().getId());

        assertTrue(inventory.remove(item.getId()));
        assertTrue(first.itemInventory().find(item.getId()).isPresent());
    }

    @Test
    void loadingPreInventoryOnlineSaveCreatesStableEmptyInventoriesForEachPlayer() throws Exception {
        AuthoritativeMatchState legacy = MatchTestFactory.create(2).state();
        for (MatchPlayer player : legacy.players()) clear(player, MatchPlayer.class, "itemInventory");

        AuthoritativeMatchState firstLoad = roundTrip(legacy);
        AuthoritativeMatchState secondLoad = roundTrip(legacy);

        for (MatchPlayer player : legacy.players()) {
            PlayerItemInventory first = firstLoad.requirePlayer(player.playerId()).itemInventory();
            PlayerItemInventory second = secondLoad.requirePlayer(player.playerId()).itemInventory();
            assertEquals(first.getId(), second.getId());
            assertEquals(player.playerId(), first.getOwnerId());
            assertEquals(player.createdAt(), first.getCreatedAt());
            assertTrue(first.items().isEmpty());
        }
        assertNotEquals(firstLoad.players().get(0).itemInventory().getId(),
                firstLoad.players().get(1).itemInventory().getId());
        assertEquals(legacy.revision(), firstLoad.revision());
        assertEquals(legacy.activePlayerId(), firstLoad.activePlayerId());
    }

    @Test
    void missingLegacyItemTimestampsUseStableFallbackWhileRetainingIdentity() throws Exception {
        AuthoritativeMatchState state = MatchTestFactory.create(2).state();
        MatchPlayer player = state.players().get(0);
        ConsumableItem item = ConsumableItem.create(ConsumableItemType.COMBAT, MatchTestFactory.NOW);
        player.itemInventory().add(item);
        clear(item, ConsumableItem.class, "createdAt");
        clear(player.itemInventory(), PlayerItemInventory.class, "createdAt");

        AuthoritativeMatchState restored = roundTrip(state);
        PlayerItemInventory inventory = restored.requirePlayer(player.playerId()).itemInventory();

        assertEquals(player.itemInventory().getId(), inventory.getId());
        assertEquals(EntityTime.LEGACY_CREATION_TIME, inventory.getCreatedAt());
        assertEquals(EntityTime.LEGACY_CREATION_TIME,
                inventory.find(item.getId()).orElseThrow().getCreatedAt());
        assertEquals(item.getType(), inventory.find(item.getId()).orElseThrow().getType());
    }

    private static AuthoritativeMatchState roundTrip(AuthoritativeMatchState state) {
        MatchSaveCodec codec = new MatchSaveCodec();
        return codec.decode(codec.encode(state, state.revision()));
    }

    private static void clear(Object target, Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, null);
    }
}
