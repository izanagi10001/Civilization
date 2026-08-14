package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;
import model.units.Worker;
import model.game.GameState;
import model.map.TerrainType;

import java.util.Map;
import java.util.Objects;

public class MovementController {
    private final GameMap gameMap;
    private final GameState state;
    public MovementController(GameMap gameMap) {
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.state = null;
    }

    public MovementController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
        this.gameMap = state.getGameMap();
    }

    public boolean moveUnit(Unit unit, Hex target) {
        if (unit == null || target == null || !unit.isAlive() || unit.getCurrentHex() == null
                || unit.getCurrentHex() == target || (unit instanceof Worker worker && worker.isWorking())) {
            return false;
        }
        Map<Hex, Integer> reachable = state == null
                ? PathFinder.getReachableHexes(gameMap, unit)
                : PathFinder.getReachableHexes(state, unit);
        Integer totalCost = reachable.get(target);
        if (totalCost == null || totalCost <= 0) return false;
        boolean enteringSea = unit.getCurrentHex().getTerrainType() != TerrainType.SEA
                && target.getTerrainType() == TerrainType.SEA;
        if (!unit.move(target, totalCost, gameMap.getGrid())) return false;
        if (enteringSea) unit.decreaseActionPoints(unit.getActionPoints());
        return true;
    }
}
