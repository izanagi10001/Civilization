package model.resources;

public class WoodInventory extends Inventory {
    public WoodInventory(int maxCapacity) {
        super(ResourceType.WOOD, maxCapacity);
    }
}