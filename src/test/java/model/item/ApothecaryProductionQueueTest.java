package model.item;

import model.buildings.Apothecary;
import model.entity.OwnerId;
import model.resources.ResourceType;
import model.resources.Treasury;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApothecaryProductionQueueTest {
    private static final Instant NOW = Instant.parse("2026-09-06T12:00:00Z");

    @Test
    void eachRecipeCompletesInOneTurnAndChargesOnlyWhenSubmitted() {
        for (ConsumableItemType type : ConsumableItemType.values()) {
            ApothecaryProductionQueue queue = new ApothecaryProductionQueue();
            Treasury treasury = fundedTreasury();
            Map<ResourceType, Integer> before = balances(treasury);

            assertTrue(queue.submit(type, treasury, NOW));
            ItemProductionOrder order = queue.activeOrder().orElseThrow();
            assertFalse(queue.canAcceptOrder());
            assertEquals(1, order.getTurnsRemaining());
            assertEquals(NOW, order.getCreatedAt());
            assertEquals(type, order.getItemType());
            before.forEach((resource, amount) -> assertEquals(
                    amount - type.getCost().getOrDefault(resource, 0), treasury.getAmount(resource)));
            Map<ResourceType, Integer> paid = balances(treasury);

            ConsumableItem completed = queue.progress(NOW.plusSeconds(30)).orElseThrow();

            assertEquals(type, completed.getType());
            assertEquals(NOW.plusSeconds(30), completed.getCreatedAt());
            assertNotEquals(order.getId(), completed.getId());
            assertTrue(queue.canAcceptOrder());
            assertTrue(queue.activeOrder().isEmpty());
            assertTrue(queue.progress(NOW.plusSeconds(60)).isEmpty());
            assertEquals(paid, balances(treasury));
            assertThrows(UnsupportedOperationException.class,
                    () -> type.getCost().put(ResourceType.FOOD, 0));
        }
    }

    @Test
    void insufficientRecipeResourcesDoNotSpendAnyOtherResource() {
        ApothecaryProductionQueue queue = new ApothecaryProductionQueue();
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.FOOD, 100);
        treasury.addResource(ResourceType.IRON, 14);
        Map<ResourceType, Integer> before = balances(treasury);

        assertFalse(queue.submit(ConsumableItemType.TELEPORT, treasury, NOW));

        assertEquals(before, balances(treasury));
        assertTrue(queue.canAcceptOrder());
        assertTrue(queue.progress(NOW.plusSeconds(1)).isEmpty());
    }

    @Test
    void invalidInputAndBusyQueueCannotChargeOrReplaceAnOrder() {
        ApothecaryProductionQueue queue = new ApothecaryProductionQueue();
        Treasury treasury = fundedTreasury();
        Map<ResourceType, Integer> before = balances(treasury);

        assertThrows(NullPointerException.class, () -> queue.submit(null, treasury, NOW));
        assertThrows(NullPointerException.class,
                () -> queue.submit(ConsumableItemType.COMBAT, treasury, null));
        assertThrows(NullPointerException.class,
                () -> queue.submit(ConsumableItemType.COMBAT, null, NOW));
        assertEquals(before, balances(treasury));
        assertTrue(queue.canAcceptOrder());

        assertTrue(queue.submit(ConsumableItemType.COMBAT, treasury, NOW));
        ItemProductionOrder accepted = queue.activeOrder().orElseThrow();
        Map<ResourceType, Integer> paid = balances(treasury);
        assertFalse(queue.submit(ConsumableItemType.MOVEMENT, treasury, NOW.plusSeconds(1)));
        assertThrows(NullPointerException.class, () -> queue.progress(null));

        assertEquals(accepted.getId(), queue.activeOrder().orElseThrow().getId());
        assertEquals(1, queue.activeOrder().orElseThrow().getTurnsRemaining());
        assertEquals(paid, balances(treasury));
        assertEquals(ConsumableItemType.COMBAT, queue.progress(NOW.plusSeconds(2))
                .orElseThrow().getType());
    }

    @Test
    void tradeReservationsCannotBeSpentOnItemProduction() {
        Treasury treasury = fundedTreasury();
        assertTrue(treasury.reserve(Map.of(ResourceType.WOOD, 95)));
        Map<ResourceType, Integer> before = balances(treasury);
        ApothecaryProductionQueue queue = new ApothecaryProductionQueue();

        assertFalse(queue.submit(ConsumableItemType.MOVEMENT, treasury, NOW));

        assertEquals(before, balances(treasury));
        assertEquals(95, treasury.getReservedAmount(ResourceType.WOOD));
        assertTrue(queue.canAcceptOrder());
    }

    @Test
    void pendingQueueSurvivesSerializationWithoutChargingOrProducingTwice() throws Exception {
        ApothecaryProductionQueue queue = new ApothecaryProductionQueue();
        Treasury treasury = fundedTreasury();
        assertTrue(queue.submit(ConsumableItemType.COMBAT, treasury, NOW));
        ItemProductionOrder original = queue.activeOrder().orElseThrow();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(queue);
            output.writeObject(treasury);
        }
        ApothecaryProductionQueue restored;
        Treasury restoredTreasury;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (ApothecaryProductionQueue) input.readObject();
            restoredTreasury = (Treasury) input.readObject();
        }
        ItemProductionOrder restoredOrder = restored.activeOrder().orElseThrow();

        assertEquals(original.getId(), restoredOrder.getId());
        assertEquals(original.getCreatedAt(), restoredOrder.getCreatedAt());
        assertEquals(1, restoredOrder.getTurnsRemaining());
        assertEquals(balances(treasury), balances(restoredTreasury));
        assertEquals(ConsumableItemType.COMBAT,
                restored.progress(NOW.plusSeconds(1)).orElseThrow().getType());
        assertTrue(restored.progress(NOW.plusSeconds(2)).isEmpty());
        assertEquals(balances(treasury), balances(restoredTreasury));
        assertTrue(queue.activeOrder().isPresent());
    }

    @Test
    void competingSubmissionsCanFundOnlyOneOrder() throws Exception {
        ApothecaryProductionQueue queue = new ApothecaryProductionQueue();
        Treasury treasury = fundedTreasury();
        var executor = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Boolean>> requests = new ArrayList<>();
            for (int index = 0; index < 12; index++) {
                requests.add(() -> queue.submit(ConsumableItemType.COMBAT, treasury, NOW));
            }
            int successes = 0;
            for (var result : executor.invokeAll(requests)) if (result.get()) successes++;

            assertEquals(1, successes);
            assertEquals(90, treasury.getAmount(ResourceType.STONE));
            assertEquals(90, treasury.getAmount(ResourceType.IRON));
            assertTrue(queue.progress(NOW.plusSeconds(1)).isPresent());
            assertTrue(queue.progress(NOW.plusSeconds(2)).isEmpty());
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void destroyedApothecaryCannotAcceptOrFinishProduction() {
        Apothecary apothecary = new Apothecary(OwnerId.create());
        Treasury treasury = fundedTreasury();
        assertTrue(apothecary.queueItem(ConsumableItemType.MOVEMENT, treasury, NOW));
        Map<ResourceType, Integer> paid = balances(treasury);

        apothecary.destroy();

        assertTrue(apothecary.progressProduction(NOW.plusSeconds(1)).isEmpty());
        assertFalse(apothecary.queueItem(ConsumableItemType.COMBAT, treasury, NOW));
        assertEquals(paid, balances(treasury));
    }

    private static Treasury fundedTreasury() {
        Treasury treasury = new Treasury(100);
        for (ResourceType type : List.of(ResourceType.FOOD, ResourceType.WOOD,
                ResourceType.STONE, ResourceType.IRON)) treasury.addResource(type, 100);
        return treasury;
    }

    private static Map<ResourceType, Integer> balances(Treasury treasury) {
        EnumMap<ResourceType, Integer> result = new EnumMap<>(ResourceType.class);
        for (ResourceType type : List.of(ResourceType.FOOD, ResourceType.WOOD,
                ResourceType.STONE, ResourceType.IRON)) result.put(type, treasury.getAmount(type));
        return Map.copyOf(result);
    }
}
