package model.buildings;

import model.entity.OwnerId;
import model.resources.ResourceType;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.production.DockProductionOrder;
import model.units.UnitType;

import java.io.Serial;

public final class Dock extends Building {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final int FOOD_PER_WORKER = 2;

    private int lastTurnYield;
    private DockProductionOrder activeProductionOrder;
    private int lastProductionTurn = Integer.MIN_VALUE;

    public Dock(OwnerId ownerId) {
        super(ownerId, 1, 2, null, 0, ResourceType.FOOD, 120, 5);
    }

    @Override
    public int produceResources() {
        return 0;
    }

    public int produceResources(GameMap gameMap) {
        if (!isActive() || gameMap == null || getCurrentHex() == null || getStationedWorkers().isEmpty()) {
            lastTurnYield = 0;
            return 0;
        }
        int remaining = getStationedWorkers().size() * FOOD_PER_WORKER;
        int produced = 0;
        for (Hex fishHex : HexUtils.getHexesInRadius(getCurrentHex().getRow(), getCurrentHex().getCol(),
                2, gameMap.getGrid()).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .filter(hex -> hex.getResourceType() == ResourceType.FOOD)
                .filter(hex -> hex.getResourceCapacity() > 0)
                .toList()) {
            int extracted = (int) Math.min(fishHex.getResourceCapacity(), remaining);
            fishHex.decreaseResource(extracted);
            produced += extracted;
            remaining -= extracted;
            if (remaining == 0) break;
        }
        lastTurnYield = produced;
        return produced;
    }

    public int getLastTurnYield() { return lastTurnYield; }

    public boolean startProduction(UnitType unitType) {
        if (!isActive() || activeProductionOrder != null || unitType == null) return false;
        activeProductionOrder = new DockProductionOrder(unitType);
        return true;
    }

    public void progressProductionTurn(int turn) {
        if (lastProductionTurn == turn) return;
        lastProductionTurn = turn;
        if (isActive() && activeProductionOrder != null) activeProductionOrder.progressTurn();
    }

    public boolean completeProduction() {
        if (activeProductionOrder == null || !activeProductionOrder.isReady()) return false;
        activeProductionOrder = null;
        return true;
    }

    public boolean cancelProduction() {
        if (activeProductionOrder == null) return false;
        activeProductionOrder = null;
        return true;
    }

    public DockProductionOrder getActiveProductionOrder() {
        return activeProductionOrder;
    }
}
