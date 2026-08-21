package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class WaterGenerator implements TerrainPopulator {
    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public WaterGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public void populate(Hex[][] map) {
        int targetCount = settings.scaleFeatureCount(60);
        Set<Hex> sea = new LinkedHashSet<>();
        List<Hex> frontier = new ArrayList<>(edgeHexes(map));
        while (sea.size() < targetCount && !frontier.isEmpty()) {
            Hex selected = frontier.remove(randomSource.nextInt(frontier.size()));
            if (!isProtectedStart(selected, map) && sea.add(selected)) {
                selected.setTerrainType(TerrainType.SEA);
                for (Hex neighbor : HexUtils.getNeighbors(selected.getRow(), selected.getCol(), map)) {
                    if (!sea.contains(neighbor) && !frontier.contains(neighbor)) frontier.add(neighbor);
                }
            }
        }
    }

    private List<Hex> edgeHexes(Hex[][] map) {
        List<Hex> result = new ArrayList<>();
        for (int row = 0; row < map.length; row++) {
            for (int col = 0; col < map[row].length; col++) {
                if (row == 0 || col == 0 || row == map.length - 1 || col == map[row].length - 1) {
                    result.add(map[row][col]);
                }
            }
        }
        return result;
    }

    private boolean isProtectedStart(Hex hex, Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        return HexUtils.getHexesInRadius(centerRow, centerCol, 4, map).contains(hex);
    }
}
