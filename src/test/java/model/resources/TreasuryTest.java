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
}
