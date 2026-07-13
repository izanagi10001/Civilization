package controller.action;

import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;

public class MovementManager {

    private final GameMap gameMap;

    public MovementManager(GameMap gameMap) {
        this.gameMap = gameMap;
    }

    public boolean moveUnit(Unit unit, Hex targetHex) {
        if (unit == null || targetHex == null) {
            return false;
        }

        int movementCost = calculateTerrainCost(targetHex);
        return unit.move(targetHex, movementCost, gameMap.getGrid());
    }

    private int calculateTerrainCost(Hex targetHex) {
        if (targetHex.getTerrainType() == null) {
            return 1;
        }

        switch (targetHex.getTerrainType().name()) {
            case "MOUNTAIN":
                return 4;
            case "FOREST":
                return 2;
            case "PLAINS":
                return 1;
            default:
                return 1;
        }
    }
}