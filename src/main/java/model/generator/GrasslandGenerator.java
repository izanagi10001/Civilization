package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GrasslandGenerator implements TerrainPopulator {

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
            Random random = new Random();
            Hex seed = candidates.get(random.nextInt(candidates.size()));
            growGrassland(seed, targetSize, map);
        }
    }

    private void spawnWildGrasslands(Hex[][] map) {
        Random random = new Random();

        int totalHexes = map.length * map[0].length;
        int numberOfClusters = totalHexes / 25;

        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;

        for (int c = 0; c < numberOfClusters; c++) {
            Hex seedHex = null;

            int attempts = map.length * map[0].length * 2;
            while (attempts-- > 0) {
                int randRow = random.nextInt(map.length);
                int randCol = random.nextInt(map[0].length);
                Hex tempHex = map[randRow][randCol];

                if (tempHex.getTerrainType() == TerrainType.PLAINS &&
                        (randRow != centerRow || randCol != centerCol)) {
                    seedHex = tempHex;
                    break;
                }
            }

            if (seedHex == null) break;

            int targetSize = random.nextInt(2) + 1;

            growGrassland(seedHex, targetSize, map);
        }
    }

    private void growGrassland(Hex seedHex, int targetSize, Hex[][] map) {
        Random random = new Random();
        seedHex.setTerrainType(TerrainType.GRASSLAND);

        List<Hex> frontiers = new ArrayList<>(HexUtils.getNeighbors(seedHex.getRow(), seedHex.getCol(), map));

        for (int i = 0; i < targetSize - 1; i++) {
            if (frontiers.isEmpty()) {
                break;
            }

            int randomIndex = random.nextInt(frontiers.size());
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
