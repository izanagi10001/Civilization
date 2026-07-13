package model.resources;

public abstract class Inventory {
    protected int amount;
    protected int maxCapacity;
    protected final ResourceType resourceType;

    public Inventory(ResourceType resourceType, int maxCapacity) {
        this.resourceType = resourceType;
        this.maxCapacity = maxCapacity;
        this.amount = 0;
    }

    public void add(int amount) {
        this.amount += amount;
        if (this.amount > this.maxCapacity) {
            this.amount = this.maxCapacity;
        }
    }

    public boolean consume(int amount) {
        if (this.amount >= amount) {
            this.amount -= amount;
            return true;
        }
        return false;
    }

    public int getAmount() {
        return amount;
    }

    public int getMaxCapacity() {
        return maxCapacity;
    }

    public void setMaxCapacity(int maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public ResourceType getResourceType() {
        return resourceType;
    }
}