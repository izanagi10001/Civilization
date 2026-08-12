package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MountainGenerator implements TerrainPopulator {

    @Override
    public void populate(Hex[][] map) {
        spawnGuaranteedMountainRange(map);
        spawnWildMountainRanges(map);
    }

    private void spawnGuaranteedMountainRange(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;
        int targetSize = 5;

        List<Hex> candidateHexes = HexUtils.getHexesInRadius(centerRow, centerCol, 5, map);

        candidateHexes.removeIf(hex -> hex.getRow() == centerRow && hex.getCol() == centerCol);

        if (candidateHexes.isEmpty()) {
            return;
        }

        Random random = new Random();
        Hex seedHex = candidateHexes.get(random.nextInt(candidateHexes.size()));

        growMountainRange(seedHex, targetSize, map);
    }

    private void spawnWildMountainRanges(Hex[][] map) {
        Random random = new Random();
        int numberOfRanges = 3;
        int targetSize = 6;
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;

        for (int c = 0; c < numberOfRanges; c++) {
            Hex seedHex = null;

            int attempts = map.length * map[0].length * 2;
            while (attempts-- > 0) {
                int randRow = random.nextInt(map.length);
                int randCol = random.nextInt(map[0].length);
                Hex tempHex = map[randRow][randCol];

                if ((randRow != centerRow || randCol != centerCol) &&
                        tempHex.getTerrainType() != TerrainType.MOUNTAIN) {

                    seedHex = tempHex;
                    break;
                }
            }

            if (seedHex == null) break;

            growMountainRange(seedHex, targetSize, map);
        }
    }

    private void growMountainRange(Hex seedHex, int targetSize, Hex[][] map) {
        Random random = new Random();
        seedHex.setTerrainType(TerrainType.MOUNTAIN);

        List<Hex> frontiers = new ArrayList<>(HexUtils.getNeighbors(seedHex.getRow(), seedHex.getCol(), map));

        for (int i = 0; i < targetSize - 1; i++) {
            if (frontiers.isEmpty()) {
                break;
            }

            int randomIndex = random.nextInt(frontiers.size());
            Hex nextMountain = frontiers.get(randomIndex);
            frontiers.remove(randomIndex);

            if (nextMountain.getTerrainType() != TerrainType.MOUNTAIN) {
                nextMountain.setTerrainType(TerrainType.MOUNTAIN);

                List<Hex> newNeighbors = HexUtils.getNeighbors(nextMountain.getRow(), nextMountain.getCol(), map);
                for (Hex neighbor : newNeighbors) {
                    if (neighbor.getTerrainType() != TerrainType.MOUNTAIN && !frontiers.contains(neighbor)) {
                        frontiers.add(neighbor);
                    }
                }
            }
        }
    }
}
