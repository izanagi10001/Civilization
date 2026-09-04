package model.generator;

import model.map.Hex;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.Objects;

public final class MapGenerator {
    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public MapGenerator(RandomSource randomSource) {
        this(randomSource, MapGenerationSettings.STANDARD);
    }

    public MapGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public Hex[][] generateMap() {
        Hex[][] map = new Hex[settings.height()][settings.width()];

        for (int row = 0; row < settings.height(); row++) {
            for (int col = 0; col < settings.width(); col++) {
                map[row][col] = new Hex(row, col, 0.0, TerrainType.PLAINS, null);
            }
        }

        new WaterGenerator(randomSource, settings).populate(map);

        MountainGenerator mountainGen = new MountainGenerator(randomSource, settings);
        mountainGen.populate(map);

        new VolcanoGenerator(randomSource, settings).populate(map);

        ForestGenerator forestGen = new ForestGenerator(randomSource, settings);
        forestGen.populate(map);

        GrasslandGenerator grasslandGen = new GrasslandGenerator(randomSource);
        grasslandGen.populate(map);

        new CoastGenerator().populate(map);

        ensureSafeStartingArea(map);

        ResourceAllocator allocator = new ResourceAllocator(randomSource);
        allocator.allocate(map);

        int centerRow = settings.height() / 2;
        int centerCol = settings.width() / 2;
        map[centerRow][centerCol].setTerrainType(TerrainType.PLAINS);
        map[centerRow][centerCol].setResourceType(null);
        map[centerRow][centerCol].setResourceCapacity(0);

        new StartingAreaResources().ensureAvailable(map, map[centerRow][centerCol]);

        return map;
    }

    private void ensureSafeStartingArea(Hex[][] map) {
        int centerRow = settings.height() / 2;
        int centerCol = settings.width() / 2;
        for (Hex hex : model.map.HexUtils.getHexesInRadius(centerRow, centerCol, 2, map)) {
            if (hex.getTerrainType() == TerrainType.SEA
                    || hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE
                    || hex.getTerrainType() == TerrainType.VOLCANO) {
                hex.setTerrainType(TerrainType.PLAINS);
            }
        }
    }

    public MapGenerationSettings getSettings() {
        return settings;
    }
}
