package model.map;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

public final class HexUtils {
    private HexUtils() {
    }

    public static List<Hex> getNeighbors(int row, int col, Hex[][] map) {
        List<Hex> neighbors = new ArrayList<>();
        if (!isValidCoordinate(row, col, map)) return neighbors;

        int[][] evenRowOffsets = {
                {-1, -1}, {-1, 0},
                {0, -1}, {0, 1},
                {1, -1}, {1, 0}
        };

        int[][] oddRowOffsets = {
                {-1, 0}, {-1, 1},
                {0, -1}, {0, 1},
                {1, 0}, {1, 1}
        };

        int[][] offsets = (row % 2 == 0) ? evenRowOffsets : oddRowOffsets;

        for (int[] offset : offsets) {
            int neighborRow = row + offset[0];
            int neighborCol = col + offset[1];

            if (isValidCoordinate(neighborRow, neighborCol, map) && map[neighborRow][neighborCol] != null) {

                neighbors.add(map[neighborRow][neighborCol]);
            }
        }
        return neighbors;
    }

    public static List<Hex> getHexesInRadius(int centerRow, int centerCol, int radius, Hex[][] map) {
        Set<Hex> result = new LinkedHashSet<>();

        if (!isValidCoordinate(centerRow, centerCol, map) || radius < 0 || map[centerRow][centerCol] == null) {
            return new ArrayList<>();
        }

        List<Hex> currentFrontier = new ArrayList<>();
        currentFrontier.add(map[centerRow][centerCol]);
        result.add(map[centerRow][centerCol]);

        for (int step = 0; step < radius; step++) {
            List<Hex> nextFrontier = new ArrayList<>();

            for (Hex hex : currentFrontier) {
                List<Hex> neighbors = getNeighbors(hex.getRow(), hex.getCol(), map);

                for (Hex neighbor : neighbors) {
                    if (!result.contains(neighbor)) {
                        result.add(neighbor);
                        nextFrontier.add(neighbor);
                    }
                }
            }
            currentFrontier = nextFrontier;
        }

        return new ArrayList<>(result);
    }

    public static void revealFogOfWar(Hex centerHex, int radius, Hex[][] map) {
        if (centerHex == null || radius < 0) return;
        ArrayDeque<Hex> frontier = new ArrayDeque<>();
        Map<Hex, Integer> distances = new HashMap<>();
        frontier.add(centerHex);
        distances.put(centerHex, 0);
        while (!frontier.isEmpty()) {
            Hex current = frontier.removeFirst();
            int distance = distances.get(current);
            current.setDiscovered(true);
            if (distance >= radius || current.getTerrainType() == TerrainType.MOUNTAIN_RANGE && current != centerHex) {
                continue;
            }
            for (Hex neighbor : getNeighbors(current.getRow(), current.getCol(), map)) {
                if (distances.containsKey(neighbor)) continue;
                distances.put(neighbor, distance + 1);
                frontier.addLast(neighbor);
            }
        }
    }

    public static int distance(GameMap gameMap, Hex start, Hex destination) {
        if (gameMap == null || start == null || destination == null) return Integer.MAX_VALUE;
        if (start == destination) return 0;
        ArrayDeque<Hex> frontier = new ArrayDeque<>();
        Map<Hex, Integer> distances = new HashMap<>();
        frontier.add(start);
        distances.put(start, 0);
        while (!frontier.isEmpty()) {
            Hex current = frontier.removeFirst();
            int nextDistance = distances.get(current) + 1;
            for (Hex neighbor : getNeighbors(current.getRow(), current.getCol(), gameMap.getGrid())) {
                if (distances.containsKey(neighbor)) continue;
                if (neighbor == destination) return nextDistance;
                distances.put(neighbor, nextDistance);
                frontier.addLast(neighbor);
            }
        }
        return Integer.MAX_VALUE;
    }

    private static boolean isValidCoordinate(int row, int col, Hex[][] map) {
        return map != null && row >= 0 && row < map.length && map[row] != null && col >= 0 && col < map[row].length;
    }
}
