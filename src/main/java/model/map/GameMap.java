package model.map;

import static model.generator.MapGenerator.MAP_HEIGHT;
import static model.generator.MapGenerator.MAP_WIDTH;

public class GameMap {

    private final Hex[][] grid;

    public GameMap() {
        this.grid = new Hex[MAP_HEIGHT][MAP_WIDTH];
        initializeGrid();
    }

    private void initializeGrid() {
        for (int row = 0; row < MAP_HEIGHT; row++) {
            for (int col = 0; col < MAP_WIDTH; col++) {
                grid[row][col] = new Hex(row, col, 0.0, TerrainType.GRASSLAND, null);
            }
        }
    }

    public Hex getHex(int row, int col) {
        if (isValidCoordinate(row, col)) {
            return grid[row][col];
        }
        return null;
    }

    public boolean isValidCoordinate(int row, int col) {
        return row >= 0 && row < MAP_HEIGHT && col >= 0 && col < MAP_WIDTH;
    }

    public Hex[][] getGrid() {
        return grid;
    }
}