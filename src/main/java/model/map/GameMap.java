package model.map;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class GameMap implements Serializable {
    @Serial
    private static final long serialVersionUID = 2L;

    private final Hex[][] grid;
    private final Map<EdgeKey, HexEdge> edges;

    public GameMap(Hex[][] grid) {
        this.grid = Objects.requireNonNull(grid, "grid");
        validateGrid(grid);
        this.edges = createEdges(grid);
    }

    public Hex getHex(int row, int col) {
        return row >= 0 && row < getHeight() && col >= 0 && col < getWidth() ? grid[row][col] : null;
    }

    public List<Hex> getAllHexes() {
        List<Hex> result = new ArrayList<>(getHeight() * getWidth());
        for (Hex[] row : grid) Collections.addAll(result, row);
        return Collections.unmodifiableList(result);
    }

    public Optional<HexEdge> getEdge(Hex first, Hex second) {
        if (!containsHex(first) || !containsHex(second) || first == second) return Optional.empty();
        return Optional.ofNullable(edges.get(EdgeKey.of(first, second)));
    }

    public List<HexEdge> getEdges() {
        return List.copyOf(edges.values());
    }

    public int getMovementCost(Hex origin, Hex destination) {
        return getEdge(origin, destination)
                .orElseThrow(() -> new IllegalArgumentException("Hexes must be adjacent map members"))
                .getMovementCostTo(destination);
    }

    public Hex[][] getGrid() { return grid; }
    public int getHeight() { return grid.length; }
    public int getWidth() { return grid[0].length; }

    private static void validateGrid(Hex[][] grid) {
        if (grid.length == 0 || grid[0] == null || grid[0].length == 0) {
            throw new IllegalArgumentException("Map cannot be empty");
        }
        int width = grid[0].length;
        for (int rowIndex = 0; rowIndex < grid.length; rowIndex++) {
            Hex[] row = grid[rowIndex];
            if (row == null || row.length != width) {
                throw new IllegalArgumentException("Map must be rectangular");
            }
            for (int colIndex = 0; colIndex < row.length; colIndex++) {
                Hex hex = row[colIndex];
                if (hex != null && (hex.getRow() != rowIndex || hex.getCol() != colIndex)) {
                    throw new IllegalArgumentException("Hex coordinates must match their grid position");
                }
            }
        }
    }

    private boolean containsHex(Hex hex) {
        return hex != null && getHex(hex.getRow(), hex.getCol()) == hex;
    }

    private static Map<EdgeKey, HexEdge> createEdges(Hex[][] grid) {
        Map<EdgeKey, HexEdge> result = new LinkedHashMap<>();
        for (Hex[] row : grid) {
            for (Hex hex : row) {
                if (hex == null) continue;
                for (Hex neighbor : HexUtils.getNeighbors(hex.getRow(), hex.getCol(), grid)) {
                    EdgeKey key = EdgeKey.of(hex, neighbor);
                    result.putIfAbsent(key, new HexEdge(hex, neighbor));
                }
            }
        }
        return result;
    }

    private record EdgeKey(int firstRow, int firstCol, int secondRow, int secondCol) implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private static EdgeKey of(Hex first, Hex second) {
            if (first.getRow() < second.getRow()
                    || first.getRow() == second.getRow() && first.getCol() <= second.getCol()) {
                return new EdgeKey(first.getRow(), first.getCol(), second.getRow(), second.getCol());
            }
            return new EdgeKey(second.getRow(), second.getCol(), first.getRow(), first.getCol());
        }
    }
}
