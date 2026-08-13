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
    private static final long serialVersionUID = 1L;

    private final Treasury treasury;
    private int baseUnitCap;
    private final TechnologyManager technologyManager;
    private final ProductionQueue unitQueue;
    private final ProductionQueue technologyQueue;

    public TownHall(OwnerId ownerId, int initialStorageCapacity, int initialUnitCap) {
        super(ownerId, 0, 2, null, 0, null);
        if (initialUnitCap <= 0) throw new IllegalArgumentException("initialUnitCap");
        treasury = new Treasury(initialStorageCapacity);
        baseUnitCap = initialUnitCap;
        technologyManager = new TechnologyManager();
        unitQueue = new ProductionQueue();
        technologyQueue = new ProductionQueue();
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
        unitQueue.progressTurn(state);
        technologyQueue.progressTurn(state);
    }

    public void setBaseUnitCap(int baseUnitCap) {
        if (baseUnitCap <= 0) throw new IllegalArgumentException("baseUnitCap");
        this.baseUnitCap = baseUnitCap;
    }

    public Treasury getTreasury() { return treasury; }
    public int getBaseUnitCap() { return baseUnitCap; }
    public TechnologyManager getTechnologyManager() { return technologyManager; }
    public ProductionQueue getUnitQueue() { return unitQueue; }
    public ProductionQueue getTechnologyQueue() { return technologyQueue; }
}
