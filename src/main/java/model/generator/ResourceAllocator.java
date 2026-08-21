package model.generator;

import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.map.TerrainType;
import model.random.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ResourceAllocator {
    private static final double DEFAULT_CAPACITY = 500.0;

    private final RandomSource randomSource;

    public ResourceAllocator(RandomSource randomSource) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
    }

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
                    case COAST:
                        allocateCoastResources(hex);
                        break;
                    case SEA:
                        allocateSeaResources(hex);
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
        if (randomSource.chance(0.20)) {
            hex.setResourceType(ResourceType.IRON);
        } else {
            hex.setResourceType(ResourceType.STONE);
        }
        hex.setResourceCapacity(DEFAULT_CAPACITY);
    }

    private void allocateGrasslandResources(Hex hex) {
        if (randomSource.chance(0.50)) {
            hex.setResourceType(ResourceType.FOOD);
            hex.setResourceCapacity(DEFAULT_CAPACITY);
        }
    }

    private void allocatePlainsResources(Hex hex) {
        if (randomSource.chance(0.15)) {
            hex.setResourceType(ResourceType.ANIMAL);
            hex.setResourceCapacity(DEFAULT_CAPACITY);
        }
    }

    private void allocateCoastResources(Hex hex) {
        if (randomSource.chance(0.35)) {
            hex.setResourceType(ResourceType.FOOD);
            hex.setResourceCapacity(DEFAULT_CAPACITY);
        }
    }

    private void allocateSeaResources(Hex hex) {
        if (randomSource.chance(0.30)) {
            hex.setResourceType(ResourceType.FOOD);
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
            Hex chosenMountain = availableMountains.get(randomSource.nextInt(availableMountains.size()));
            chosenMountain.setResourceType(ResourceType.IRON);
        }
    }
}
