package controller;

import model.generator.MapGenerationSettings;
import model.generator.MapGenerator;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapEcologyRegressionTest {
    private static final List<Long> SEEDS = List.of(1L, 7L, 31L, 91L, 404L, 9121L, 28_026L, 48_021L);

    @Test
    void standardMapsRemainStrategicVariedAndOpeningSafeAcrossSeeds() {
        for (long seed : SEEDS) {
            Hex[][] grid = new MapGenerator(new DeterministicRandom(seed), MapGenerationSettings.STANDARD)
                    .generateMap();
            Map<TerrainType, Integer> counts = terrainCounts(grid);
            int area = MapGenerationSettings.STANDARD.area();
            int water = counts.getOrDefault(TerrainType.SEA, 0);

            assertEquals(32, grid.length, "height for seed " + seed);
            assertEquals(40, grid[0].length, "width for seed " + seed);
            assertTrue(water >= area * 0.12 && water <= area * 0.28, "water balance for seed " + seed);
            for (TerrainType terrain : TerrainType.values()) {
                assertTrue(counts.getOrDefault(terrain, 0) > 0, terrain + " missing for seed " + seed);
            }
            assertOpeningGuarantees(grid, seed);
            assertClustered(grid, TerrainType.FOREST, 0.72, seed);
            assertClustered(grid, TerrainType.GRASSLAND, 0.62, seed);
        }
    }

    private static Map<TerrainType, Integer> terrainCounts(Hex[][] grid) {
        Map<TerrainType, Integer> counts = new EnumMap<>(TerrainType.class);
        for (Hex[] row : grid) for (Hex hex : row) counts.merge(hex.getTerrainType(), 1, Integer::sum);
        return counts;
    }

    private static void assertOpeningGuarantees(Hex[][] grid, long seed) {
        Hex center = grid[grid.length / 2][grid[0].length / 2];
        List<Hex> opening = HexUtils.getNeighbors(center.getRow(), center.getCol(), grid);
        assertEquals(TerrainType.PLAINS, center.getTerrainType(), "town terrain for seed " + seed);
        assertTrue(HexUtils.getHexesInRadius(center.getRow(), center.getCol(), 2, grid).stream()
                .noneMatch(hex -> hex.getTerrainType() == TerrainType.SEA
                        || hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE), "safe radius for seed " + seed);
        assertTrue(count(opening, TerrainType.GRASSLAND, ResourceType.FOOD) >= 2, "farm sites for seed " + seed);
        assertTrue(count(opening, TerrainType.FOREST, ResourceType.WOOD) >= 1, "wood site for seed " + seed);
        assertTrue(count(opening, TerrainType.MOUNTAIN, ResourceType.STONE) >= 1, "stone site for seed " + seed);
        assertTrue(count(opening, TerrainType.MOUNTAIN, ResourceType.IRON) >= 1, "iron site for seed " + seed);
    }

    private static long count(List<Hex> hexes, TerrainType terrain, ResourceType resource) {
        return hexes.stream().filter(hex -> hex.getTerrainType() == terrain)
                .filter(hex -> hex.getResourceType() == resource).count();
    }

    private static void assertClustered(Hex[][] grid, TerrainType terrain, double minimumRatio, long seed) {
        long total = 0;
        long connected = 0;
        for (Hex[] row : grid) for (Hex hex : row) {
            if (hex.getTerrainType() != terrain) continue;
            total++;
            if (HexUtils.getNeighbors(hex.getRow(), hex.getCol(), grid).stream()
                    .anyMatch(neighbor -> neighbor.getTerrainType() == terrain)) connected++;
        }
        assertTrue(total > 0 && (double) connected / total >= minimumRatio,
                terrain + " is too fragmented for seed " + seed);
    }
}
