package model.buildings;

import model.map.Hex;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.technology.TechnologyManager;

public class TownHall extends Building {

    private Treasury treasury;
    private int baseUnitCap;
    private TechnologyManager technologyManager;

    public TownHall(Hex currentHex, int initialStorageCapacity, int initialUnitCap) {
        super(currentHex, 0, 2, null, 0, null);
        this.treasury = new Treasury(initialStorageCapacity);
        this.baseUnitCap = initialUnitCap;
        this.technologyManager = new TechnologyManager();
    }

    @Override
    public void produceResources() {
        if (isActive) {
            treasury.addResource(ResourceType.WOOD, 1);
            treasury.addResource(ResourceType.FOOD, 1);
        }
    }

    @Override
    public void handleMissedUpkeep() {
    }

    public Treasury getTreasury() {
        return treasury;
    }

    public int getBaseUnitCap() {
        return baseUnitCap;
    }

    public void setBaseUnitCap(int baseUnitCap) {
        this.baseUnitCap = baseUnitCap;
    }

    public TechnologyManager getTechnologyManager() {
        return technologyManager;
    }
}