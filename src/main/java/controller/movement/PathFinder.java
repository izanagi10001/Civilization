package controller.movement;

import model.map.GameMap;
import model.map.Hex;
import java.util.*;

public class PathFinder {

    public static Map<Hex, Integer> getReachableHexes(GameMap gameMap, Hex startHex, int availableAP) {
        Map<Hex, Integer> costSoFar = new HashMap<>();
        if (startHex == null || availableAP <= 0) return costSoFar;

        PriorityQueue<HexNode> frontier = new PriorityQueue<>(Comparator.comparingInt(n -> n.cost));
        frontier.add(new HexNode(startHex, 0));
        costSoFar.put(startHex, 0);

        while (!frontier.isEmpty()) {
            HexNode current = frontier.poll();

            for (Hex next : getNeighbors(gameMap, current.hex)) {
                int stepCost = getTerrainCost(next);
                int newCost = costSoFar.get(current.hex) + stepCost;

                if (newCost <= availableAP) {
                    if (!costSoFar.containsKey(next) || newCost < costSoFar.get(next)) {
                        costSoFar.put(next, newCost);
                        frontier.add(new HexNode(next, newCost));
                    }
                }
            }
        }
        return costSoFar;
    }

    private static List<Hex> getNeighbors(GameMap gameMap, Hex hex) {
        List<Hex> neighbors = new ArrayList<>();
        Hex[][] grid = gameMap.getGrid();
        int row = hex.getRow();
        int col = hex.getCol();

        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                Hex other = grid[r][c];
                if (other != null && isNeighbor(row, col, r, c)) {
                    neighbors.add(other);
                }
            }
        }
        return neighbors;
    }

    private static boolean isNeighbor(int r1, int c1, int r2, int c2) {
        int dc = Math.abs(c1 - c2);
        int dr = Math.abs(r1 - r2);
        if (dc == 0 && dr == 1) return true;
        if (dc == 1) {
            if (c1 % 2 == 0) return r2 == r1 || r2 == r1 - 1;
            else return r2 == r1 || r2 == r1 + 1;
        }
        return false;
    }

    private static int getTerrainCost(Hex hex) {
        if (hex.getTerrainType() == null) return 1;
        switch (hex.getTerrainType().name()) {
            case "MOUNTAIN": return 4;
            case "FOREST": return 2;
            default: return 1;
        }
    }

    private static class HexNode {
        Hex hex;
        int cost;
        HexNode(Hex hex, int cost) { this.hex = hex; this.cost = cost; }
    }
}