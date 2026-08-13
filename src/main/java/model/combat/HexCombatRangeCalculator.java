package model.combat;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;

public final class HexCombatRangeCalculator implements CombatRangeCalculator {
    @Override
    public int distance(GameMap gameMap, Hex first, Hex second) {
        if (gameMap == null || first == null || second == null) return -1;
        if (first == second) return 0;
        if (gameMap.getEdge(first, second).isPresent()) return 1;
        return HexUtils.getNeighbors(first.getRow(), first.getCol(), gameMap.getGrid()).stream()
                .anyMatch(neighbor -> gameMap.getEdge(neighbor, second).isPresent()) ? 2 : -1;
    }
}
