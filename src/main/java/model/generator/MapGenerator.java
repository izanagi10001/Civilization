package model.generator;

import model.map.Hex;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.Objects;

public final class MapGenerator {

    public static final int MAP_WIDTH = 20;
    public static final int MAP_HEIGHT = 20;

    private final RandomSource randomSource;

    public MapGenerator(RandomSource randomSource) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
    }

    public Hex[][] generateMap() {
        Hex[][] map = new Hex[MAP_HEIGHT][MAP_WIDTH];

        for (int row = 0; row < MAP_HEIGHT; row++) {
            for (int col = 0; col < MAP_WIDTH; col++) {
                map[row][col] = new Hex(row, col, 0.0, TerrainType.PLAINS, null);
            }
        }

        MountainGenerator mountainGen = new MountainGenerator(randomSource);
        mountainGen.populate(map);

        ForestGenerator forestGen = new ForestGenerator(randomSource);
        forestGen.populate(map);

        GrasslandGenerator grasslandGen = new GrasslandGenerator(randomSource);
        grasslandGen.populate(map);

        ResourceAllocator allocator = new ResourceAllocator(randomSource);
        allocator.allocate(map);

        int centerRow = MAP_HEIGHT / 2;
        int centerCol = MAP_WIDTH / 2;
        map[centerRow][centerCol].setTerrainType(TerrainType.PLAINS);
        map[centerRow][centerCol].setResourceType(null);
        map[centerRow][centerCol].setResourceCapacity(0);

        return map;
    }
}
