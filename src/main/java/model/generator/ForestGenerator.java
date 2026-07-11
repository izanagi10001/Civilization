package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static model.generator.MapGenerator.MAP_HEIGHT;
import static model.generator.MapGenerator.MAP_WIDTH;

public class ForestGenerator implements TerrainPopulator {


    @Override
    public void populate(Hex[][] map) {
        spawnStartingForests(map);
        spawnWildForests(map);

    }

    public void spawnStartingForests(Hex[][] map) {
        int centerRow = MAP_HEIGHT / 2;
        int centerCol = MAP_WIDTH / 2;

        Set<Hex> validHexes = new HashSet<>();

        List<Hex> radius1 = HexUtils.getNeighbors(centerRow, centerCol, map);
        validHexes.addAll(radius1);

        for (Hex hex: radius1) {
            List<Hex> radius2 = HexUtils.getNeighbors(hex.getRow(), hex.getCol(), map);
            validHexes.addAll(radius2);

        }

        validHexes.remove(map[centerRow][centerCol]);

        List<Hex> hexList = new ArrayList<>(validHexes);

        Random random = new Random();
        int forestsToSpawn = 4;

        for (int i = 0; i < forestsToSpawn; i++ ) {
            int randomIndex = random.nextInt(hexList.size());

            Hex selectedHex = hexList.get(randomIndex);

            selectedHex.setTerrainType(TerrainType.FOREST);

            hexList.remove(randomIndex);

        }



    }

    public void spawnWildForests(Hex[][] map) {
        Random random = new Random();
        int numberOfClusters = 4;
        int clusterSize = 6;
        int centerRow = MAP_HEIGHT / 2;
        int centerCol = MAP_WIDTH / 2;
        for (int i = 1; i < clusterSize; i++) {
            Hex seedHex = null;
            while (true) {
                int randRow = random.nextInt(MAP_HEIGHT);
                int randCol = random.nextInt(MAP_WIDTH);
                Hex tempHex = map[randRow][randCol];


                if (tempHex.getTerrainType() != TerrainType.FOREST && (randRow != centerRow || randCol != centerCol) ) {
                    seedHex = tempHex;
                    seedHex.setTerrainType(TerrainType.FOREST);
                    break;

            }
        }
            List<Hex> frontiers = new ArrayList<>();
            frontiers.addAll(HexUtils.getNeighbors(seedHex.getRow(), seedHex.getCol(), map));

            for (int a = 0; a < clusterSize - 1; a++) {
                if (frontiers.isEmpty()) {
                    break;
                }

                int randomIndex = random.nextInt(frontiers.size());
                Hex nextForest = frontiers.get(randomIndex);

                frontiers.remove(randomIndex);

                nextForest.setTerrainType(TerrainType.FOREST);


                List<Hex> newNeighbors = HexUtils.getNeighbors(nextForest.getRow(), nextForest.getCol(), map);
                for (Hex neighbor: newNeighbors) {
                    if (neighbor.getTerrainType() != TerrainType.FOREST && !frontiers.contains(neighbor)) {
                        frontiers.add(neighbor);
                    }
                }
            }

    }



    }
}
