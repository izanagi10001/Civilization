package model.resources;

import java.io.Serial;
import java.io.Serializable;

public final class Inventory implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private int amount;
    private int maxCapacity;
    private final ResourceType resourceType;

    public Inventory(ResourceType resourceType, int maxCapacity) {
        if (resourceType == null || maxCapacity < 0) throw new IllegalArgumentException("Invalid inventory");
        this.resourceType = resourceType;
        this.maxCapacity = maxCapacity;
    }

    public void add(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        this.amount = (int) Math.min((long) this.amount + amount, maxCapacity);
    }

    public boolean consume(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        if (this.amount < amount) return false;
        this.amount -= amount;
        return true;
    }

    public void setMaxCapacity(int maxCapacity) {
        if (maxCapacity < 0) throw new IllegalArgumentException("maxCapacity");
        this.maxCapacity = maxCapacity;
        amount = Math.min(amount, maxCapacity);
    }

    public int getAmount() { return amount; }
    public int getMaxCapacity() { return maxCapacity; }
    public ResourceType getResourceType() { return resourceType; }
}
