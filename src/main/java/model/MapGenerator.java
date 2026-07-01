package model;

import java.util.ArrayList;
import java.util.List;

public class MapGenerator {
    public static final int MAP_WIDTH = 20;
    public static final int MAP_HEIGHT = 20;

    public Hex[][]  generateMap() {

        Hex[][] map = new Hex[MAP_WIDTH][MAP_HEIGHT];

        for (int row = 0; row < MAP_HEIGHT; row++) {
            for (int col = 0; col <MAP_WIDTH ; col++) {

                map[row][col] = new Hex(row, col, 0.0, TerrainType.PLAINS, null);
            }
        }
        return map;

    }

    private List<Hex> getNeighbors(int row, int col, Hex map[][]) {
        List<Hex> neighbors = new ArrayList<>();

        int[][] evenRowOffsets = {
                {-1,-1}, {-1,0},
                {0, -1}, {0, 1},
                {1, -1}, {1,0}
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
}
