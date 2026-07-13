package model.resources;

public class FoodInventory extends Inventory {
    public FoodInventory(int maxCapacity) {
        super(ResourceType.FOOD, maxCapacity);
    }
}