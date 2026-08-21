package model.combat;

import model.map.GameMap;
import model.map.Hex;

@FunctionalInterface
public interface CombatRangeCalculator {
    int distance(GameMap gameMap, Hex first, Hex second);
}
