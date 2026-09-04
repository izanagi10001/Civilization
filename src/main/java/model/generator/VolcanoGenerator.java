package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class VolcanoGenerator implements TerrainPopulator {
    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public VolcanoGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public void populate(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerColumn = map[0].length / 2;
        List<Hex> protectedArea = HexUtils.getHexesInRadius(centerRow, centerColumn, 6, map);
        List<Hex> candidates = new ArrayList<>();
        for (Hex[] row : map) {
            for (Hex hex : row) {
                if ((hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE
                        || hex.getTerrainType() == TerrainType.MOUNTAIN)
                        && !protectedArea.contains(hex)) {
                    candidates.add(hex);
                }
            }
        }
        int targetCount = Math.min(candidates.size(), settings.scaleFeatureCount(1));
        for (int index = 0; index < targetCount && !candidates.isEmpty(); index++) {
            Hex selected = candidates.remove(randomSource.nextInt(candidates.size()));
            selected.setTerrainType(TerrainType.VOLCANO);
            selected.setResourceType(null);
            selected.setResourceCapacity(0);
            candidates.removeIf(hex -> HexUtils.getNeighbors(selected.getRow(), selected.getCol(), map)
                    .contains(hex));
        }
    }
}
