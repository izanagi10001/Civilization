package model;

import java.util.ArrayList;
import java.util.List;

import static model.MapGenerator.MAP_HEIGHT;
import static model.MapGenerator.MAP_WIDTH;

public class HexUtils {

    public static List<Hex> getNeighbors(int row, int col, Hex map[][]) {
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
