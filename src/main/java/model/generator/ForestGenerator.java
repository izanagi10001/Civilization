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

public final class ForestGenerator implements TerrainPopulator {
    private final RandomSource randomSource;
    private final MapGenerationSettings settings;

    public ForestGenerator(RandomSource randomSource, MapGenerationSettings settings) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public void populate(Hex[][] map) {
        spawnStartingForests(map);
        spawnWildForests(map);

    }

    public void spawnStartingForests(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;

        Set<Hex> validHexes = new LinkedHashSet<>();

        List<Hex> radius1 = HexUtils.getNeighbors(centerRow, centerCol, map).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.PLAINS)
                .toList();
        validHexes.addAll(radius1);

        for (Hex hex: radius1) {
            List<Hex> radius2 = HexUtils.getNeighbors(hex.getRow(), hex.getCol(), map);
            radius2.stream().filter(neighbor -> neighbor.getTerrainType() == TerrainType.PLAINS)
                    .forEach(validHexes::add);

        }

        validHexes.remove(map[centerRow][centerCol]);

        List<Hex> hexList = new ArrayList<>(validHexes);

        int forestsToSpawn = 4;

        int spawnCount = Math.min(forestsToSpawn, hexList.size());
        for (int i = 0; i < spawnCount; i++ ) {
            int randomIndex = randomSource.nextInt(hexList.size());

            Hex selectedHex = hexList.get(randomIndex);

            selectedHex.setTerrainType(TerrainType.FOREST);

            hexList.remove(randomIndex);

        }



    }

    public void spawnWildForests(Hex[][] map) {
        int numberOfClusters = settings.scaleFeatureCount(4);
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        for (int i = 0; i < numberOfClusters; i++) {
            Hex seedHex = null;
            int attempts = map.length * map[0].length * 2;
            while (attempts-- > 0) {
                int randRow = randomSource.nextInt(map.length);
                int randCol = randomSource.nextInt(map[0].length);
                Hex tempHex = map[randRow][randCol];


                if (tempHex.getTerrainType() == TerrainType.PLAINS
                        && (randRow != centerRow || randCol != centerCol)) {
                    seedHex = tempHex;
                    seedHex.setTerrainType(TerrainType.FOREST);
                    break;

                }

            }
            if (seedHex == null) break;
            int clusterSize = 5 + randomSource.nextInt(5);
            List<Hex> frontiers = new ArrayList<>();
            frontiers.addAll(HexUtils.getNeighbors(seedHex.getRow(), seedHex.getCol(), map));

            for (int a = 0; a < clusterSize - 1; a++) {
                if (frontiers.isEmpty()) {
                    break;
                }

                int randomIndex = randomSource.nextInt(frontiers.size());
                Hex nextForest = frontiers.get(randomIndex);

                frontiers.remove(randomIndex);

                if (nextForest.getTerrainType() != TerrainType.PLAINS) continue;
                nextForest.setTerrainType(TerrainType.FOREST);


                List<Hex> newNeighbors = HexUtils.getNeighbors(nextForest.getRow(), nextForest.getCol(), map);
                for (Hex neighbor: newNeighbors) {
                    if (neighbor.getTerrainType() == TerrainType.PLAINS && !frontiers.contains(neighbor)) {
                        frontiers.add(neighbor);
                    }
                }
            }

        }



    }
}
