package model.map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static model.generator.MapGenerator.MAP_HEIGHT;
import static model.generator.MapGenerator.MAP_WIDTH;

public class HexUtils {

    public static List<Hex> getNeighbors(int row, int col, Hex map[][]) {
        List<Hex> neighbors = new ArrayList<>();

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

            if (neighborRow >= 0 && neighborRow < MAP_HEIGHT &&
                    neighborCol >= 0 && neighborCol < MAP_WIDTH) {

                neighbors.add(map[neighborRow][neighborCol]);
            }
        }
        return neighbors;
    }

    public static List<Hex> getHexesInRadius(int centerRow, int centerCol, int radius, Hex[][] map) {
        Set<Hex> result = new HashSet<>();

        if (centerRow < 0 || centerRow >= MAP_HEIGHT || centerCol < 0 || centerCol >= MAP_WIDTH) {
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
}