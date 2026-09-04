package server.map;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.HexUtils;
import model.map.TerrainType;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiplayerMapCatalogTest {
    private static final Set<ResourceType> CORE_RESOURCES = Set.of(
            ResourceType.FOOD,
            ResourceType.WOOD,
            ResourceType.STONE,
            ResourceType.IRON
    );

    @Test
    void standardCatalogProvidesThreeBalancedMapsForTwoToFourPlayers() {
        MultiplayerMapCatalog catalog = MultiplayerMapCatalog.standard();
        MapBalanceValidator validator = new MapBalanceValidator();

        assertEquals(Set.of("BALANCED_PANGAEA", "TWIN_CONTINENTS", "ISLAND_CHAINS"),
                catalog.availableMapIds());
        for (String mapId : catalog.availableMapIds()) {
            assertEquals(Set.of(2, 3, 4), catalog.supportedPlayerCounts(mapId));
            for (int playerCount = 2; playerCount <= 4; playerCount++) {
                PreparedMultiplayerMap prepared = catalog.prepare(mapId, playerCount);
                MapBalanceReport report = validator.validate(prepared);

                assertTrue(report.valid(), () -> mapId + ": " + report.violations());
                assertEquals(playerCount, prepared.spawns().size());
                assertTrue(prepared.gameMap().getWidth() * prepared.gameMap().getHeight() >= 1_600);
                for (MapSpawn spawn : prepared.spawns()) {
                    assertEquals(CORE_RESOURCES, resourcesNear(prepared.gameMap(), spawn));
                }
            }
        }
    }

    @Test
    void templatesAreDeterministicAndReturnIsolatedMapInstances() {
        MultiplayerMapCatalog catalog = MultiplayerMapCatalog.standard();
        for (String mapId : catalog.availableMapIds()) {
            PreparedMultiplayerMap first = catalog.prepare(mapId, 4);
            PreparedMultiplayerMap second = catalog.prepare(mapId, 4);

            assertNotSame(first.gameMap(), second.gameMap());
            assertEquals(fingerprint(first.gameMap()), fingerprint(second.gameMap()));
            first.spawnHex(0).setTerrainType(TerrainType.SEA);
            assertFalse(second.spawnHex(0).getTerrainType().isWater());
        }
    }

    @Test
    void catalogRejectsUnknownMapsAndUnsupportedPlayerCounts() {
        MultiplayerMapCatalog catalog = MultiplayerMapCatalog.standard();

        assertThrows(IllegalArgumentException.class, () -> catalog.prepare("UNKNOWN", 2));
        assertThrows(IllegalArgumentException.class, () -> catalog.prepare("BALANCED_PANGAEA", 1));
        assertThrows(IllegalArgumentException.class, () -> catalog.prepare("BALANCED_PANGAEA", 5));
    }

    private static Set<ResourceType> resourcesNear(GameMap map, MapSpawn spawn) {
        EnumSet<ResourceType> resources = EnumSet.noneOf(ResourceType.class);
        for (Hex hex : HexUtils.getHexesInRadius(spawn.row(), spawn.column(), 2, map.getGrid())) {
            if (hex.getResourceType() != null
                    && CORE_RESOURCES.contains(hex.getResourceType())
                    && hex.getResourceCapacity() > 0) {
                resources.add(hex.getResourceType());
            }
        }
        return resources;
    }

    private static String fingerprint(GameMap map) {
        StringBuilder result = new StringBuilder(map.getWidth() * map.getHeight() * 8);
        for (Hex hex : map.getAllHexes()) {
            result.append(hex.getTerrainType()).append(':')
                    .append(hex.getResourceType()).append(':')
                    .append(hex.getResourceCapacity()).append(';');
        }
        for (HexEdge edge : map.getEdges()) {
            if (edge.hasRiver()) {
                result.append('R').append(edge.getFirstHex().getRow()).append(',')
                        .append(edge.getFirstHex().getCol()).append('-')
                        .append(edge.getSecondHex().getRow()).append(',')
                        .append(edge.getSecondHex().getCol()).append(';');
            }
        }
        return result.toString();
    }
}
