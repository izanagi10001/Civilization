package model.buildings;

import model.entity.OwnerId;
import model.game.GameState;
import model.production.ProductionQueue;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyManager;

import java.io.Serial;

public final class TownHall extends Building {
    @Serial
    private static final long serialVersionUID = 2L;
    private static final int BASE_HEALTH = 200;
    private static final int BASE_DEFENSE = 10;

    private final Treasury treasury;
    private int baseUnitCap;
    private final TechnologyManager technologyManager;
    private final ProductionQueue productionQueue;
    private TownHallLevel level;
    private int health;
    private int maxHealth;
    private int defense;

    public TownHall(OwnerId ownerId, int initialStorageCapacity, int initialUnitCap) {
        super(ownerId, 0, 2, null, 0, null);
        if (initialUnitCap <= 0) throw new IllegalArgumentException("initialUnitCap");
        treasury = new Treasury(initialStorageCapacity);
        baseUnitCap = initialUnitCap;
        technologyManager = new TechnologyManager();
        productionQueue = new ProductionQueue();
        level = TownHallLevel.BASE_CAMP;
        maxHealth = BASE_HEALTH;
        health = maxHealth;
        defense = BASE_DEFENSE;
    }

    @Override
    public int produceResources() {
        if (isActive()) {
            treasury.addResource(ResourceType.WOOD, 1);
            treasury.addResource(ResourceType.FOOD, 1);
        }
        return 0;
    }

    public void progressProduction(GameState state) {
        productionQueue.progressTurn(state);
    }

    public boolean upgradeTo(TownHallLevel targetLevel) {
        if (!isActive() || level.next().filter(targetLevel::equals).isEmpty()) return false;
        level = targetLevel;
        treasury.upgradeAllCapacities(targetLevel.getStorageCapacityBonus());
        baseUnitCap += targetLevel.getUnitCapacityBonus();
        heal(targetLevel.getCompletionHealing());
        return true;
    }

    public int applyDamage(int incomingDamage) {
        if (incomingDamage < 0) throw new IllegalArgumentException("incomingDamage");
        if (!isActive() || incomingDamage == 0) return 0;
        int appliedDamage = Math.min(health, Math.max(0, incomingDamage - defense));
        health -= appliedDamage;
        if (health == 0) destroy();
        return appliedDamage;
    }

    public int heal(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount");
        if (!isActive()) return 0;
        int previousHealth = health;
        health = Math.min(maxHealth, health + amount);
        return health - previousHealth;
    }

    public void applyDefensiveArchitecture() {
        if (!isActive()) return;
        maxHealth = Math.max(maxHealth, 350);
        defense = Math.max(defense, 30);
        health = Math.min(maxHealth, health + 150);
    }

    public void setBaseUnitCap(int baseUnitCap) {
        if (baseUnitCap <= 0) throw new IllegalArgumentException("baseUnitCap");
        this.baseUnitCap = baseUnitCap;
    }

    public Treasury getTreasury() { return treasury; }
    public int getBaseUnitCap() { return baseUnitCap; }
    public TechnologyManager getTechnologyManager() { return technologyManager; }
    public ProductionQueue getProductionQueue() { return productionQueue; }
    public TownHallLevel getLevel() { return level; }
    public int getHealth() { return health; }
    public int getMaxHealth() { return maxHealth; }
    public int getDefense() { return defense; }
}
