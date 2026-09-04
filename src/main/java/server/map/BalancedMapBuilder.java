package server.map;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.resources.ResourceType;

import java.util.List;

final class BalancedMapBuilder {
    private static final double RESOURCE_CAPACITY = 500.0;
    private final Hex[][] grid;

    BalancedMapBuilder(int width, int height, TerrainType initialTerrain) {
        grid = new Hex[height][width];
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                grid[row][column] = new Hex(row, column, 0, initialTerrain, null);
            }
        }
    }

    int width() {
        return grid[0].length;
    }

    int height() {
        return grid.length;
    }

    TerrainType terrainAt(int row, int column) {
        return grid[row][column].getTerrainType();
    }

    void setTerrain(int row, int column, TerrainType terrain) {
        Hex hex = grid[row][column];
        hex.setTerrainType(terrain);
        if (terrain == TerrainType.MOUNTAIN_RANGE || terrain == TerrainType.VOLCANO) clearResource(hex);
    }

    void paintEllipse(
            int centerRow,
            int centerColumn,
            int rowRadius,
            int columnRadius,
            TerrainType terrain
    ) {
        for (int row = 0; row < height(); row++) {
            for (int column = 0; column < width(); column++) {
                double rowDistance = (double) (row - centerRow) / rowRadius;
                double columnDistance = (double) (column - centerColumn) / columnRadius;
                if (rowDistance * rowDistance + columnDistance * columnDistance <= 1.0) {
                    setTerrain(row, column, terrain);
                }
            }
        }
    }

    void decorateLand(int salt) {
        for (int row = 0; row < height(); row++) {
            for (int column = 0; column < width(); column++) {
                if (terrainAt(row, column) != TerrainType.PLAINS) continue;
                int value = stableValue(row, column, salt);
                if (value % 17 < 3) setTerrain(row, column, TerrainType.FOREST);
                else if (value % 7 < 3) setTerrain(row, column, TerrainType.GRASSLAND);
                else if (value % 47 == 0) setTerrain(row, column, TerrainType.MOUNTAIN);
            }
        }
    }

    void normalizeCoasts() {
        for (int row = 0; row < height(); row++) {
            for (int column = 0; column < width(); column++) {
                Hex hex = grid[row][column];
                if (hex.getTerrainType() != TerrainType.PLAINS
                        && hex.getTerrainType() != TerrainType.GRASSLAND) continue;
                if (HexUtils.getNeighbors(row, column, grid).stream()
                        .anyMatch(neighbor -> neighbor.getTerrainType() == TerrainType.SEA)) {
                    setTerrain(row, column, TerrainType.COAST);
                }
            }
        }
    }

    void allocateAmbientResources(int salt) {
        for (int row = 0; row < height(); row++) {
            for (int column = 0; column < width(); column++) {
                Hex hex = grid[row][column];
                int value = stableValue(row, column, salt);
                switch (hex.getTerrainType()) {
                    case FOREST -> setResource(hex, ResourceType.WOOD);
                    case MOUNTAIN -> setResource(hex, value % 4 == 0 ? ResourceType.IRON : ResourceType.STONE);
                    case GRASSLAND -> {
                        if (value % 3 != 0) setResource(hex, ResourceType.FOOD);
                    }
                    case PLAINS -> {
                        if (value % 13 == 0) setResource(hex, ResourceType.ANIMAL);
                    }
                    case COAST, SEA -> {
                        if (value % 5 == 0) setResource(hex, ResourceType.FOOD);
                    }
                    default -> clearResource(hex);
                }
            }
        }
    }

    void prepareStartingArea(MapSpawn spawn) {
        Hex center = grid[spawn.row()][spawn.column()];
        for (Hex hex : HexUtils.getHexesInRadius(spawn.row(), spawn.column(), 2, grid)) {
            if (!hex.getTerrainType().isBuildableLand()) hex.setTerrainType(TerrainType.PLAINS);
            clearResource(hex);
        }
        center.setTerrainType(TerrainType.PLAINS);
        List<Hex> neighbors = HexUtils.getNeighbors(spawn.row(), spawn.column(), grid);
        if (neighbors.size() != 6) throw new IllegalArgumentException("spawn requires six adjacent hexes");
        setSite(neighbors.get(0), TerrainType.GRASSLAND, ResourceType.FOOD);
        setSite(neighbors.get(1), TerrainType.GRASSLAND, ResourceType.FOOD);
        setSite(neighbors.get(2), TerrainType.FOREST, ResourceType.WOOD);
        setSite(neighbors.get(3), TerrainType.MOUNTAIN, ResourceType.STONE);
        setSite(neighbors.get(4), TerrainType.MOUNTAIN, ResourceType.IRON);
        setSite(neighbors.get(5), TerrainType.PLAINS, null);
    }

    GameMap build() {
        return new GameMap(grid);
    }

    static void addVerticalRiver(GameMap map, int column, int firstRow, int lastRow) {
        for (int row = firstRow; row < lastRow; row++) {
            Hex first = map.getHex(row, column);
            Hex second = map.getHex(row + 1, column);
            if (first != null && second != null
                    && !first.getTerrainType().isWater()
                    && !second.getTerrainType().isWater()) {
                map.getEdge(first, second).ifPresent(edge -> edge.setRiver(true));
            }
        }
    }

    private static void setSite(Hex hex, TerrainType terrain, ResourceType resource) {
        hex.setTerrainType(terrain);
        if (resource == null) clearResource(hex);
        else setResource(hex, resource);
    }

    private static void setResource(Hex hex, ResourceType resource) {
        hex.setResourceType(resource);
        hex.setResourceCapacity(RESOURCE_CAPACITY);
    }

    private static void clearResource(Hex hex) {
        hex.setResourceType(null);
        hex.setResourceCapacity(0);
    }

    private static int stableValue(int row, int column, int salt) {
        int value = row * 73_856_093 ^ column * 19_349_663 ^ salt * 83_492_791;
        return value == Integer.MIN_VALUE ? 0 : Math.abs(value);
    }
}
