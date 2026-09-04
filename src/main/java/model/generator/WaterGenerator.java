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
        int targetCount = settings.scaleFeatureCount(68);
        Set<Hex> sea = new LinkedHashSet<>();
        List<Hex> frontier = oceanSeeds(map);
        while (sea.size() < targetCount && !frontier.isEmpty()) {
            Hex selected = frontier.remove(randomSource.nextInt(frontier.size()));
            if (!isProtectedStart(selected, map) && sea.add(selected)) {
                selected.setTerrainType(TerrainType.SEA);
                for (Hex neighbor : HexUtils.getNeighbors(selected.getRow(), selected.getCol(), map)) {
                    if (!sea.contains(neighbor) && !frontier.contains(neighbor)) frontier.add(neighbor);
                }
            }
        }
        growInlandSea(map, sea);
    }

    private List<Hex> oceanSeeds(Hex[][] map) {
        List<Hex> edge = edgeHexes(map);
        List<Hex> result = new ArrayList<>();
        int seedCount = Math.min(edge.size(), Math.max(5, settings.scaleFeatureCount(2)));
        while (result.size() < seedCount && !edge.isEmpty()) {
            result.add(edge.remove(randomSource.nextInt(edge.size())));
        }
        return result;
    }

    private void growInlandSea(Hex[][] map, Set<Hex> sea) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        List<Hex> candidates = new ArrayList<>(HexUtils.getHexesInRadius(centerRow, centerCol, 11, map));
        Set<Hex> innerRing = new LinkedHashSet<>(HexUtils.getHexesInRadius(centerRow, centerCol, 6, map));
        candidates.removeIf(hex -> innerRing.contains(hex) || hex.getTerrainType() != TerrainType.PLAINS);
        if (candidates.isEmpty()) return;
        Hex seed = candidates.get(randomSource.nextInt(candidates.size()));
        List<Hex> frontier = new ArrayList<>();
        frontier.add(seed);
        int target = Math.max(6, settings.scaleFeatureCount(3));
        int added = 0;
        while (added < target && !frontier.isEmpty()) {
            Hex selected = frontier.remove(randomSource.nextInt(frontier.size()));
            if (isProtectedStart(selected, map) || !sea.add(selected)) continue;
            selected.setTerrainType(TerrainType.SEA);
            added++;
            for (Hex neighbor : HexUtils.getNeighbors(selected.getRow(), selected.getCol(), map)) {
                if (neighbor.getTerrainType() == TerrainType.PLAINS
                        && !sea.contains(neighbor) && !frontier.contains(neighbor)) {
                    frontier.add(neighbor);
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
