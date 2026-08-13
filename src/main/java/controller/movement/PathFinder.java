package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.units.Explorer;
import model.units.Unit;
import java.util.*;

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
        PriorityQueue<Node> f = new PriorityQueue<>(Comparator.comparingInt(n -> n.c));
        f.add(new Node(startHex, 0));
        cost.put(startHex, 0);
        while (!f.isEmpty()) {
            Node curr = f.poll();
            if (curr.c > cost.getOrDefault(curr.h, Integer.MAX_VALUE)) continue;
            for (Hex n : HexUtils.getNeighbors(curr.h.getRow(), curr.h.getCol(), gameMap.getGrid())) {
                if (!n.isDiscovered() && !isExplorer) continue;
                if (n != startHex && !n.canAcceptUnit(unit)) continue;
                int c = curr.c + n.getTerrainType().getMovementCost();
                if (c <= unit.getActionPoints() && (!cost.containsKey(n) || c < cost.get(n))) {
                    cost.put(n, c);
                    f.add(new Node(n, c));
                }
            }
        }
        return cost;
    }
    private record Node(Hex h, int c) {
    }
}
