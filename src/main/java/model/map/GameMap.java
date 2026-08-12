package model.map;

import model.generator.MapGenerator;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class GameMap implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Hex[][] grid;

    public GameMap() {
        this(new MapGenerator().generateMap());
    }

    public GameMap(Hex[][] grid) {
        this.grid = Objects.requireNonNull(grid, "grid");
        validateGrid(grid);
    }

    public Hex getHex(int row, int col) {
        return row >= 0 && row < getHeight() && col >= 0 && col < getWidth() ? grid[row][col] : null;
    }

    public List<Hex> getAllHexes() {
        List<Hex> result = new ArrayList<>(getHeight() * getWidth());
        for (Hex[] row : grid) Collections.addAll(result, row);
        return Collections.unmodifiableList(result);
    }

    public Hex[][] getGrid() { return grid; }
    public int getHeight() { return grid.length; }
    public int getWidth() { return grid[0].length; }

    private static void validateGrid(Hex[][] grid) {
        if (grid.length == 0 || grid[0] == null || grid[0].length == 0) {
            throw new IllegalArgumentException("Map cannot be empty");
        }
        int width = grid[0].length;
        for (Hex[] row : grid) {
            if (row == null || row.length != width) {
                throw new IllegalArgumentException("Map must be rectangular");
            }
        }
    }
}
