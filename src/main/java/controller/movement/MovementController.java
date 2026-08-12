package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;
import model.units.Worker;

import java.util.Map;
import java.util.Objects;

public class MovementController {
    private final GameMap gameMap;
    public MovementController(GameMap gameMap) {
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
    }

    public boolean moveUnit(Unit unit, Hex target) {
        if (unit == null || target == null || !unit.isAlive() || unit.getCurrentHex() == null
                || unit.getCurrentHex() == target || (unit instanceof Worker worker && worker.isWorking())) {
            return false;
        }
        Map<Hex, Integer> reachable = PathFinder.getReachableHexes(gameMap, unit.getCurrentHex(), unit.getActionPoints());
        Integer totalCost = reachable.get(target);
        return totalCost != null && totalCost > 0 && unit.move(target, totalCost, gameMap.getGrid());
    }
}
