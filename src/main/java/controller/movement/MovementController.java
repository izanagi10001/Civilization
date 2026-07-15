package controller.movement;

import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;

public class MovementController {

    private final GameMap gameMap;

    public MovementController(GameMap gameMap) {
        this.gameMap = gameMap;
    }

    public boolean moveUnit(Unit unit, Hex targetHex) {
        if (unit == null || targetHex == null || !unit.isAlive()) {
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
            case "GRASSLAND":
            default:
                return 1;
        }
    }
}