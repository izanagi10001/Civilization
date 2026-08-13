package model.map;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
        if (centerHex == null) return;

        List<Hex> visibleHexes = getHexesInRadius(centerHex.getRow(), centerHex.getCol(), radius, map);

        for (Hex hex : visibleHexes) {
            hex.setDiscovered(true);
        }
    }

    private static boolean isValidCoordinate(int row, int col, Hex[][] map) {
        return map != null && row >= 0 && row < map.length && map[row] != null && col >= 0 && col < map[row].length;
    }
}
