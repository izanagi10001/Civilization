package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.units.Explorer;
import model.units.Unit;
import model.game.GameState;
import model.movement.TerrainTraversalRules;
import model.technology.TechnologyType;
import model.units.UnitDomain;
import model.climate.MapPosition;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;

public final class PathFinder {
    private PathFinder() {
    }

    public static Map<Hex, Integer> getReachableHexes(GameMap gameMap, Unit unit) {
        return getReachableHexes(gameMap, unit, hex -> TerrainTraversalRules.canEnter(unit, hex, false));
    }

    public static Map<Hex, Integer> getReachableHexes(GameState state, Unit unit) {
        if (state == null) return new HashMap<>();
        boolean sailingUnlocked = state.isPlayerOwned(unit)
                && state.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.SAILING);
        return getReachableHexes(state.getGameMap(), unit,
                hex -> TerrainTraversalRules.canEnter(unit, hex, sailingUnlocked)
                        && !state.getClimateState().isTerrainBlocked(
                        new MapPosition(hex.getRow(), hex.getCol()), state.getCurrentTurn()),
                hex -> state.getClimateState().getSeason().movementPenalty(hex.getTerrainType()));
    }

    private static Map<Hex, Integer> getReachableHexes(GameMap gameMap, Unit unit,
                                                        Predicate<Hex> traversalRule) {
        return getReachableHexes(gameMap, unit, traversalRule, ignored -> 0);
    }

    private static Map<Hex, Integer> getReachableHexes(GameMap gameMap, Unit unit,
                                                        Predicate<Hex> traversalRule,
                                                        java.util.function.ToIntFunction<Hex> movementPenalty) {
        Map<Hex, Integer> cost = new HashMap<>();
        if (gameMap == null || unit == null || !unit.isAlive() || unit.getCurrentHex() == null
                || unit.getActionPoints() <= 0 || !unit.getCurrentHex().containsUnit(unit)) {
            return cost;
        }
        Hex startHex = unit.getCurrentHex();
        boolean isExplorer = unit instanceof Explorer;
        PriorityQueue<Node> frontier = new PriorityQueue<>(Comparator.comparingInt(Node::cost));
        frontier.add(new Node(startHex, 0));
        cost.put(startHex, 0);
        while (!frontier.isEmpty()) {
            Node current = frontier.poll();
            if (current.cost() > cost.getOrDefault(current.hex(), Integer.MAX_VALUE)) continue;
            if (unit.getDomain() == UnitDomain.LAND
                    && startHex.getTerrainType() != model.map.TerrainType.SEA
                    && current.hex().getTerrainType() == model.map.TerrainType.SEA) continue;
            for (Hex neighbor : HexUtils.getNeighbors(
                    current.hex().getRow(), current.hex().getCol(), gameMap.getGrid())) {
                if (!neighbor.isDiscovered() && !isExplorer) continue;
                if (!traversalRule.test(neighbor)) continue;
                if (neighbor != startHex && !neighbor.canAcceptUnit(unit)) continue;
                int nextCost = current.cost() + gameMap.getMovementCost(current.hex(), neighbor)
                        + movementPenalty.applyAsInt(neighbor);
                if (nextCost <= unit.getActionPoints()
                        && (!cost.containsKey(neighbor) || nextCost < cost.get(neighbor))) {
                    cost.put(neighbor, nextCost);
                    frontier.add(new Node(neighbor, nextCost));
                }
            }
        }
        return cost;
    }

    private record Node(Hex hex, int cost) {
    }
}
