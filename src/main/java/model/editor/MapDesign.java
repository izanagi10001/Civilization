package model.editor;

import model.generator.MapGenerationSettings;
import model.map.TerrainType;
import model.resources.ResourceType;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public final class MapDesign implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final double DEFAULT_RESOURCE_CAPACITY = 500.0;

    private final int width;
    private final int height;
    private final TerrainType[][] terrain;
    private final ResourceType[][] resources;
    private final Set<MapDesignEdge> rivers;
    private final Set<MapDesignEdge> walls;

    public MapDesign(int width, int height) {
        new MapGenerationSettings(width, height);
        this.width = width;
        this.height = height;
        terrain = new TerrainType[height][width];
        resources = new ResourceType[height][width];
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) terrain[row][column] = TerrainType.PLAINS;
        }
        rivers = new LinkedHashSet<>();
        walls = new LinkedHashSet<>();
    }

    private MapDesign(MapDesign source) {
        width = source.width;
        height = source.height;
        terrain = copy(source.terrain);
        resources = copy(source.resources);
        rivers = new LinkedHashSet<>(source.rivers);
        walls = new LinkedHashSet<>(source.walls);
    }

    public MapDesign withTerrain(int row, int column, TerrainType terrainType) {
        requireCoordinate(row, column);
        MapDesign changed = new MapDesign(this);
        changed.terrain[row][column] = Objects.requireNonNull(terrainType, "terrainType");
        if (!isResourceCompatible(terrainType, changed.resources[row][column])) {
            changed.resources[row][column] = null;
        }
        changed.removeInvalidEdges(row, column);
        return changed;
    }

    public MapDesign withResource(int row, int column, ResourceType resourceType) {
        requireCoordinate(row, column);
        ResourceType normalized = resourceType == ResourceType.NONE ? null : resourceType;
        if (!isResourceCompatible(terrain[row][column], normalized)) {
            throw new IllegalArgumentException("That resource is not compatible with this terrain");
        }
        MapDesign changed = new MapDesign(this);
        changed.resources[row][column] = normalized;
        return changed;
    }

    public MapDesign toggledRiver(MapDesignEdge edge) {
        MapDesign changed = checkedEdgeCopy(edge);
        if (!changed.rivers.remove(edge)) changed.rivers.add(edge);
        return changed;
    }

    public MapDesign toggledWall(MapDesignEdge edge) {
        MapDesign changed = checkedEdgeCopy(edge);
        if (!isWallTerrain(changed.terrain[edge.firstRow()][edge.firstColumn()])
                || !isWallTerrain(changed.terrain[edge.secondRow()][edge.secondColumn()])) {
            throw new IllegalArgumentException("Walls require two buildable land hexes");
        }
        if (!changed.walls.remove(edge)) changed.walls.add(edge);
        return changed;
    }

    public boolean canStartGame() {
        int centerRow = height / 2;
        int centerColumn = width / 2;
        if (!getTerrain(centerRow, centerColumn).isBuildableLand()) return false;
        int availableNeighbors = 0;
        int[][] offsets = centerRow % 2 == 0
                ? new int[][]{{-1, -1}, {-1, 0}, {0, -1}, {0, 1}, {1, -1}, {1, 0}}
                : new int[][]{{-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, 0}, {1, 1}};
        for (int[] offset : offsets) {
            int row = centerRow + offset[0];
            int column = centerColumn + offset[1];
            if (contains(row, column) && getTerrain(row, column).isBuildableLand()) availableNeighbors++;
        }
        return availableNeighbors >= 5;
    }

    public int width() { return width; }
    public int height() { return height; }
    public TerrainType getTerrain(int row, int column) {
        requireCoordinate(row, column);
        return terrain[row][column];
    }
    public ResourceType getResource(int row, int column) {
        requireCoordinate(row, column);
        return resources[row][column];
    }
    public Set<MapDesignEdge> rivers() { return Set.copyOf(rivers); }
    public Set<MapDesignEdge> walls() { return Set.copyOf(walls); }

    public static boolean isResourceCompatible(TerrainType terrain, ResourceType resource) {
        if (resource == null || resource == ResourceType.NONE) return true;
        return switch (resource) {
            case WOOD -> terrain == TerrainType.FOREST;
            case STONE, IRON -> terrain == TerrainType.MOUNTAIN;
            case FOOD -> terrain == TerrainType.PLAINS || terrain == TerrainType.GRASSLAND
                    || terrain == TerrainType.COAST || terrain == TerrainType.SEA;
            case ANIMAL -> terrain == TerrainType.PLAINS || terrain == TerrainType.GRASSLAND;
            case NONE -> true;
        };
    }

    private MapDesign checkedEdgeCopy(MapDesignEdge edge) {
        Objects.requireNonNull(edge, "edge");
        requireCoordinate(edge.firstRow(), edge.firstColumn());
        requireCoordinate(edge.secondRow(), edge.secondColumn());
        return new MapDesign(this);
    }

    private void removeInvalidEdges(int row, int column) {
        if (isWallTerrain(terrain[row][column])) return;
        walls.removeIf(edge -> edge.firstRow() == row && edge.firstColumn() == column
                || edge.secondRow() == row && edge.secondColumn() == column);
    }

    private boolean contains(int row, int column) {
        return row >= 0 && row < height && column >= 0 && column < width;
    }

    private void requireCoordinate(int row, int column) {
        if (!contains(row, column)) throw new IndexOutOfBoundsException("Map coordinate");
    }

    private static boolean isWallTerrain(TerrainType terrain) {
        return terrain != null && terrain.isBuildableLand();
    }

    private static TerrainType[][] copy(TerrainType[][] source) {
        TerrainType[][] result = new TerrainType[source.length][];
        for (int row = 0; row < source.length; row++) result[row] = source[row].clone();
        return result;
    }

    private static ResourceType[][] copy(ResourceType[][] source) {
        ResourceType[][] result = new ResourceType[source.length][];
        for (int row = 0; row < source.length; row++) result[row] = source[row].clone();
        return result;
    }
}
