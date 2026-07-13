package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.map.TerrainType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ResourceAllocator {

    private final Random random = new Random();
    private final double DEFAULT_CAPACITY = 500.0;

    public void allocate(Hex[][] map) {
        for (int row = 0; row < map.length; row++) {
            for (int col = 0; col < map[0].length; col++) {
                Hex hex = map[row][col];

                switch (hex.getTerrainType()) {
                    case FOREST:
                        allocateForestResources(hex);
                        break;
                    case MOUNTAIN:
                        allocateMountainResources(hex);
                        break;
                    case GRASSLAND:
                        allocateGrasslandResources(hex);
                        break;
                    case PLAINS:
                        allocatePlainsResources(hex);
                        break;
                    default:
                        break;
                }
            }
        }

        ensureEarlyIronAccess(map);
    }


    private void allocateForestResources(Hex hex) {
        hex.setResourceType(ResourceType.WOOD);
        hex.setResourceCapacity(DEFAULT_CAPACITY);
    }

    private void allocateMountainResources(Hex hex) {
        if (random.nextInt(100) < 20) {
            hex.setResourceType(ResourceType.IRON);
        } else {
            hex.setResourceType(ResourceType.STONE);
        }
        hex.setResourceCapacity(DEFAULT_CAPACITY);
    }

    private void allocateGrasslandResources(Hex hex) {
        // سبزه‌زارها 50 درصد احتمال دارد گندم داشته باشند
        if (random.nextInt(100) < 50) {
            hex.setResourceType(ResourceType.FOOD);
            hex.setResourceCapacity(DEFAULT_CAPACITY);
        }
    }

    private void allocatePlainsResources(Hex hex) {
        if (random.nextInt(100) < 15) {
            hex.setResourceType(ResourceType.ANIMAL);
            hex.setResourceCapacity(DEFAULT_CAPACITY);
        }
    }


    private void ensureEarlyIronAccess(Hex[][] map) {
        int centerRow = map.length / 2;
        int centerCol = map[0].length / 2;

        List<Hex> startingRadius = HexUtils.getHexesInRadius(centerRow, centerCol, 5, map);
        List<Hex> availableMountains = new ArrayList<>();
        boolean hasIron = false;

        for (Hex hex : startingRadius) {
            if (hex.getTerrainType() == TerrainType.MOUNTAIN) {
                availableMountains.add(hex);
                if (hex.getResourceType() == ResourceType.IRON) {
                    hasIron = true;
                    break;
                }
            }
        }

        if (!hasIron && !availableMountains.isEmpty()) {
            Hex chosenMountain = availableMountains.get(random.nextInt(availableMountains.size()));
            chosenMountain.setResourceType(ResourceType.IRON);
        }
    }
}