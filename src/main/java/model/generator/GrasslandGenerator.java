package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class GrasslandGenerator implements TerrainPopulator {
    private final RandomSource randomSource;

    public GrasslandGenerator(RandomSource randomSource) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
    }

    @Override
    public void populate(Hex[][] map) {
        spawnGuaranteedGrassland(map);
        spawnWildGrasslands(map);
    }

    private void spawnGuaranteedGrassland(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        int targetSize = 2;

        List<Hex> candidates = HexUtils.getHexesInRadius(centerRow, centerCol, 4, map);

        candidates.removeIf(hex -> hex.getTerrainType() != TerrainType.PLAINS ||
                (hex.getRow() == centerRow && hex.getCol() == centerCol));

        if (!candidates.isEmpty()) {
            Hex seed = candidates.get(randomSource.nextInt(candidates.size()));
            growGrassland(seed, targetSize, map);
        }
    }

    private void spawnWildGrasslands(Hex[][] map) {
        int totalHexes = map.length * map[0].length;
        int numberOfClusters = totalHexes / 25;

        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;

        for (int c = 0; c < numberOfClusters; c++) {
            Hex seedHex = null;

            int attempts = map.length * map[0].length * 2;
            while (attempts-- > 0) {
                int randRow = randomSource.nextInt(map.length);
                int randCol = randomSource.nextInt(map[0].length);
                Hex tempHex = map[randRow][randCol];

                if (tempHex.getTerrainType() == TerrainType.PLAINS &&
                        (randRow != centerRow || randCol != centerCol)) {
                    seedHex = tempHex;
                    break;
                }
            }

            if (seedHex == null) break;

            int targetSize = randomSource.nextInt(2) + 1;

            growGrassland(seedHex, targetSize, map);
        }
    }

    private void growGrassland(Hex seedHex, int targetSize, Hex[][] map) {
        seedHex.setTerrainType(TerrainType.GRASSLAND);

        List<Hex> frontiers = new ArrayList<>(HexUtils.getNeighbors(seedHex.getRow(), seedHex.getCol(), map));

        for (int i = 0; i < targetSize - 1; i++) {
            if (frontiers.isEmpty()) {
                break;
            }

            int randomIndex = randomSource.nextInt(frontiers.size());
            Hex nextHex = frontiers.get(randomIndex);
            frontiers.remove(randomIndex);

            if (nextHex.getTerrainType() == TerrainType.PLAINS) {
                nextHex.setTerrainType(TerrainType.GRASSLAND);

                List<Hex> newNeighbors = HexUtils.getNeighbors(nextHex.getRow(), nextHex.getCol(), map);
                for (Hex neighbor : newNeighbors) {
                    if (neighbor.getTerrainType() == TerrainType.PLAINS && !frontiers.contains(neighbor)) {
                        frontiers.add(neighbor);
                    }
                }
            }
        }
    }
}
