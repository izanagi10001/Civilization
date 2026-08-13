package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.units.Explorer;
import model.units.Unit;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

public final class PathFinder {
    private PathFinder() {
    }

    public static Map<Hex, Integer> getReachableHexes(GameMap gameMap, Unit unit) {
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
            for (Hex neighbor : HexUtils.getNeighbors(
                    current.hex().getRow(), current.hex().getCol(), gameMap.getGrid())) {
                if (!neighbor.isDiscovered() && !isExplorer) continue;
                if (neighbor != startHex && !neighbor.canAcceptUnit(unit)) continue;
                int nextCost = current.cost() + gameMap.getMovementCost(current.hex(), neighbor);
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
