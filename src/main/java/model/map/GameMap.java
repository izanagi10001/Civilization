package model.map;

import java.util.Random;
import static model.generator.MapGenerator.MAP_HEIGHT;
import static model.generator.MapGenerator.MAP_WIDTH;

public class GameMap {

    private final Hex[][] grid;
    private final Random random;

    public GameMap() {
        this.grid = new Hex[MAP_HEIGHT][MAP_WIDTH];
        this.random = new Random();
        initializeGrid();
    }

    private void initializeGrid() {
        int centerRow = MAP_HEIGHT / 2;
        int centerCol = MAP_WIDTH / 2;

        for (int row = 0; row < MAP_HEIGHT; row++) {
            for (int col = 0; col < MAP_WIDTH; col++) {
                if (row == centerRow && col == centerCol) {
                    grid[row][col] = new Hex(row, col, 0.0, TerrainType.GRASSLAND, null);
                    continue;
                }

                TerrainType type = TerrainType.GRASSLAND;
                int rand = random.nextInt(10);

                if (rand < 2) {
                    type = TerrainType.MOUNTAIN;
                } else if (rand < 5) {
                    type = TerrainType.FOREST;
                }

                grid[row][col] = new Hex(row, col, 0.0, type, null);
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