package model.buildings;

import model.entity.OwnerId;
import model.game.GameState;
import model.production.ProductionQueue;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyManager;

import java.io.Serial;
import java.util.Map;

public final class TownHall extends Building implements MultiResourceProducer {
    @Serial
    private static final long serialVersionUID = 3L;
    private static final int BASE_HEALTH = 200;
    private static final int BASE_DEFENSE = 10;
    private static final Map<ResourceType, Integer> BASE_PRODUCTION = Map.of(
            ResourceType.FOOD, 1,
            ResourceType.WOOD, 3
    );

    private final Treasury treasury;
    private int baseUnitCap;
    private final TechnologyManager technologyManager;
    private final ProductionQueue productionQueue;
    private TownHallLevel level;

    public TownHall(OwnerId ownerId, int initialStorageCapacity, int initialUnitCap) {
        super(ownerId, 0, 2, null, 0, null, BASE_HEALTH, BASE_DEFENSE);
        if (initialUnitCap <= 0) throw new IllegalArgumentException("initialUnitCap");
        treasury = new Treasury(initialStorageCapacity);
        baseUnitCap = initialUnitCap;
        technologyManager = new TechnologyManager();
        productionQueue = new ProductionQueue();
        level = TownHallLevel.BASE_CAMP;
    }

    @Override
    public Map<ResourceType, Integer> getBaseProduction() {
        return BASE_PRODUCTION;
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

    public void applyDefensiveArchitecture() {
        if (isActive()) improveDefenses(350, 30, 150);
    }

    public void setBaseUnitCap(int baseUnitCap) {
        if (baseUnitCap <= 0) throw new IllegalArgumentException("baseUnitCap");
        this.baseUnitCap = baseUnitCap;
    }

    public Treasury getTreasury() { return treasury; }
    public int getBaseUnitCap() { return baseUnitCap; }
    public int getMilitaryUnitCap() { return level.getMilitaryUnitCap(); }
    public TechnologyManager getTechnologyManager() { return technologyManager; }
    public ProductionQueue getProductionQueue() { return productionQueue; }
    public TownHallLevel getLevel() { return level; }
    public int getHealth() { return getHitPoints(); }
    public int getMaxHealth() { return getMaxHitPoints(); }
}
