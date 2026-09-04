package model.generator;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class RiverGenerator {
    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public RiverGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public void populate(GameMap gameMap) {
        List<Hex> sources = gameMap.getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.MOUNTAIN
                        || hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE
                        || hex.getTerrainType() == TerrainType.VOLCANO)
                .toList();
        if (sources.isEmpty()) return;
        int riverCount = settings.scaleFeatureCount(3);
        for (int index = 0; index < riverCount; index++) {
            growRiver(gameMap, sources.get(randomSource.nextInt(sources.size())), 6 + randomSource.nextInt(5));
        }
    }

    private void growRiver(GameMap gameMap, Hex source, int targetLength) {
        Hex current = source;
        List<Hex> visited = new ArrayList<>();
        visited.add(source);
        for (int step = 0; step < targetLength; step++) {
            List<Hex> candidates = HexUtils.getNeighbors(current.getRow(), current.getCol(), gameMap.getGrid())
                    .stream()
                    .filter(hex -> !visited.contains(hex))
                    .sorted(Comparator.comparingInt(hex -> distanceToMapEdge(gameMap, hex)))
                    .toList();
            if (candidates.isEmpty()) return;
            int selectionBound = Math.min(3, candidates.size());
            Hex next = candidates.get(randomSource.nextInt(selectionBound));
            gameMap.getEdge(current, next).ifPresent(edge -> edge.setRiver(true));
            visited.add(next);
            current = next;
            if (current.getTerrainType() == TerrainType.SEA) return;
        }
    }

    private int distanceToMapEdge(GameMap gameMap, Hex hex) {
        return Math.min(Math.min(hex.getRow(), gameMap.getHeight() - 1 - hex.getRow()),
                Math.min(hex.getCol(), gameMap.getWidth() - 1 - hex.getCol()));
    }
}
