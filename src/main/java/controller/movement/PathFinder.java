package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.units.Explorer;
import java.util.*;

public final class PathFinder {
    private PathFinder() {
    }

    public static Map<Hex, Integer> getReachableHexes(GameMap gm, Hex sh, int ap) {
        Map<Hex, Integer> cost = new HashMap<>();
        if (sh == null || ap <= 0 || sh.getUnit() == null) return cost;
        boolean isExplorer = sh.getUnit() instanceof Explorer;
        PriorityQueue<Node> f = new PriorityQueue<>(Comparator.comparingInt(n -> n.c));
        f.add(new Node(sh, 0));
        cost.put(sh, 0);
        while (!f.isEmpty()) {
            Node curr = f.poll();
            if (curr.c > cost.getOrDefault(curr.h, Integer.MAX_VALUE)) continue;
            for (Hex n : HexUtils.getNeighbors(curr.h.getRow(), curr.h.getCol(), gm.getGrid())) {
                if (!n.isDiscovered() && !isExplorer) continue;
                if (n.getUnit() != null && n != sh) continue;
                int c = curr.c + n.getTerrainType().getMovementCost();
                if (c <= ap && (!cost.containsKey(n) || c < cost.get(n))) {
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
