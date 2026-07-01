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


}
