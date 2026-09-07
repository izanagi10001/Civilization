package model.resources;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreasuryTest {
    @Test
    void failedPurchaseDoesNotConsumeAnyResource() {
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);
        treasury.addResource(ResourceType.STONE, 5);

        boolean spent = treasury.spend(Map.of(
                ResourceType.WOOD, 10,
                ResourceType.STONE, 10));

        assertFalse(spent);
        assertEquals(20, treasury.getAmount(ResourceType.WOOD));
        assertEquals(5, treasury.getAmount(ResourceType.STONE));
    }

    @Test
    void successfulPurchaseConsumesEveryCostExactlyOnce() {
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);
        treasury.addResource(ResourceType.STONE, 15);

        assertTrue(treasury.spend(Map.of(
                ResourceType.WOOD, 10,
                ResourceType.STONE, 10)));
        assertEquals(10, treasury.getAmount(ResourceType.WOOD));
        assertEquals(5, treasury.getAmount(ResourceType.STONE));
    }

    @Test
    void inventoryRejectsNegativeMutations() {
        Inventory inventory = new Inventory(ResourceType.FOOD, 100);

        assertThrows(IllegalArgumentException.class, () -> inventory.add(-1));
        assertThrows(IllegalArgumentException.class, () -> inventory.consume(-1));
        assertThrows(IllegalArgumentException.class, () -> inventory.setMaxCapacity(-1));
    }

    @Test
    void reservationsCannotBeDoubleSpentAndAlwaysKeepRefundCapacity() {
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.WOOD, 20);

        assertTrue(treasury.reserve(Map.of(ResourceType.WOOD, 15)));
        assertEquals(5, treasury.getAmount(ResourceType.WOOD));
        assertEquals(15, treasury.getReservedAmount(ResourceType.WOOD));
        assertFalse(treasury.spend(Map.of(ResourceType.WOOD, 6)));

        treasury.addResource(ResourceType.WOOD, 100);

        assertEquals(85, treasury.getAmount(ResourceType.WOOD));
        assertTrue(treasury.releaseReservation(Map.of(ResourceType.WOOD, 15)));
        assertEquals(100, treasury.getAmount(ResourceType.WOOD));
        assertEquals(0, treasury.getReservedAmount(ResourceType.WOOD));
    }

    @Test
    void committedReservationConsumesThePhysicalInventoryExactlyOnce() {
        Treasury treasury = new Treasury(100);
        treasury.addResource(ResourceType.STONE, 20);
        assertTrue(treasury.reserve(Map.of(ResourceType.STONE, 12)));

        assertTrue(treasury.commitReservation(Map.of(ResourceType.STONE, 12)));

        assertEquals(8, treasury.getAmount(ResourceType.STONE));
        assertEquals(0, treasury.getReservedAmount(ResourceType.STONE));
        assertFalse(treasury.commitReservation(Map.of(ResourceType.STONE, 12)));
    }
}
