package model.resources;

public class StoneInventory extends Inventory {
    public StoneInventory(int maxCapacity) {
        super(ResourceType.STONE, maxCapacity);
    }
}