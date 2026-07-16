package model.map;

import model.generator.MapGenerator;

public class GameMap {

    private final Hex[][] grid;

    public GameMap() {
        this.grid = new MapGenerator().generateMap();
    }

    public Hex getHex(int row, int col) {
        if (isValidCoordinate(row, col)) {
            return grid[row][col];
        }
        return null;
    }

    public boolean isValidCoordinate(int row, int col) {
        return row >= 0 && row < grid.length && col >= 0 && col < grid[0].length;
    }

    public Hex[][] getGrid() {
        return grid;
    }
}