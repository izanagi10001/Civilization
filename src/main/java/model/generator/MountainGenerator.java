package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MountainGenerator implements TerrainPopulator {
    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public MountainGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public void populate(Hex[][] map) {
        spawnStartingMountains(map);
        spawnGuaranteedMountainRange(map);
        spawnWildMountainRanges(map);
    }

    private void spawnStartingMountains(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        List<Hex> candidateHexes = HexUtils.getHexesInRadius(centerRow, centerCol, 5, map);
        List<Hex> protectedStartingArea = HexUtils.getHexesInRadius(centerRow, centerCol, 2, map);
        candidateHexes.removeIf(hex -> hex.getTerrainType() != TerrainType.PLAINS
                || protectedStartingArea.contains(hex));
        if (candidateHexes.isEmpty()) return;
        Hex seedHex = candidateHexes.get(randomSource.nextInt(candidateHexes.size()));
        growMountainRange(seedHex, 3, map, TerrainType.MOUNTAIN);
    }

    private void spawnGuaranteedMountainRange(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        int targetSize = 5 + randomSource.nextInt(3);

        List<Hex> candidateHexes = HexUtils.getHexesInRadius(centerRow, centerCol, 10, map);
        List<Hex> protectedStartingArea = HexUtils.getHexesInRadius(centerRow, centerCol, 6, map);

        candidateHexes.removeIf(hex -> hex.getTerrainType() != TerrainType.PLAINS
                || protectedStartingArea.contains(hex));

        if (candidateHexes.isEmpty()) {
            return;
        }

        Hex seedHex = candidateHexes.get(randomSource.nextInt(candidateHexes.size()));

        growMountainRange(seedHex, targetSize, map, TerrainType.MOUNTAIN);
    }

    private void spawnWildMountainRanges(Hex[][] map) {
        int numberOfRanges = settings.scaleFeatureCount(2);
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;

        for (int c = 0; c < numberOfRanges; c++) {
            Hex seedHex = null;

            int attempts = map.length * map[0].length * 2;
            while (attempts-- > 0) {
                int randRow = randomSource.nextInt(map.length);
                int randCol = randomSource.nextInt(map[0].length);
                Hex tempHex = map[randRow][randCol];

                if ((randRow != centerRow || randCol != centerCol)
                        && tempHex.getTerrainType() == TerrainType.PLAINS
                        && !HexUtils.getHexesInRadius(centerRow, centerCol, 4, map).contains(tempHex)) {

                    seedHex = tempHex;
                    break;
                }
            }

            if (seedHex == null) break;

            growMountainRange(seedHex, 5 + randomSource.nextInt(4), map, TerrainType.MOUNTAIN_RANGE);
        }
    }

    private void growMountainRange(Hex seedHex, int targetSize, Hex[][] map, TerrainType terrainType) {
        seedHex.setTerrainType(terrainType);

        List<Hex> frontiers = new ArrayList<>(HexUtils.getNeighbors(seedHex.getRow(), seedHex.getCol(), map));

        for (int i = 0; i < targetSize - 1; i++) {
            if (frontiers.isEmpty()) {
                break;
            }

            int randomIndex = randomSource.nextInt(frontiers.size());
            Hex nextMountain = frontiers.get(randomIndex);
            frontiers.remove(randomIndex);

            if (nextMountain.getTerrainType() == TerrainType.PLAINS) {
                nextMountain.setTerrainType(terrainType);

                List<Hex> newNeighbors = HexUtils.getNeighbors(nextMountain.getRow(), nextMountain.getCol(), map);
                for (Hex neighbor : newNeighbors) {
                    if (neighbor.getTerrainType() == TerrainType.PLAINS && !frontiers.contains(neighbor)) {
                        frontiers.add(neighbor);
                    }
                }
            }
        }
    }
}
