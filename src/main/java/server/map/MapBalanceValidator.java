package server.map;

import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.resources.ResourceType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MapBalanceValidator {
    private static final int MINIMUM_MAP_AREA = 1_600;
    private static final int MINIMUM_SPAWN_DISTANCE = 16;
    private static final int MAXIMUM_NEAREST_DISTANCE_SPREAD = 2;
    private static final int MINIMUM_EXPANSION_HEXES = 45;
    private static final Set<ResourceType> CORE_RESOURCES = Set.of(
            ResourceType.FOOD,
            ResourceType.WOOD,
            ResourceType.STONE,
            ResourceType.IRON
    );

    public MapBalanceReport validate(PreparedMultiplayerMap preparedMap) {
        GameMap map = preparedMap.gameMap();
        List<String> violations = new ArrayList<>();
        validateDimensions(map, violations);
        validateTerrainFeatures(map, violations);
        for (MapSpawn spawn : preparedMap.spawns()) validateSpawn(map, spawn, violations);
        List<Integer> nearestDistances = nearestSpawnDistances(preparedMap);
        int minimumDistance = nearestDistances.stream().mapToInt(Integer::intValue).min().orElse(0);
        int maximumDistance = nearestDistances.stream().mapToInt(Integer::intValue).max().orElse(0);
        if (minimumDistance < MINIMUM_SPAWN_DISTANCE) {
            violations.add("spawn distance is below " + MINIMUM_SPAWN_DISTANCE);
        }
        if (maximumDistance - minimumDistance > MAXIMUM_NEAREST_DISTANCE_SPREAD) {
            violations.add("nearest opponent distances are not balanced");
        }
        return new MapBalanceReport(
                preparedMap.mapId(),
                preparedMap.spawns().size(),
                minimumDistance,
                maximumDistance,
                violations
        );
    }

    private static void validateDimensions(GameMap map, List<String> violations) {
        if (map.getWidth() * map.getHeight() < MINIMUM_MAP_AREA) {
            violations.add("map is too small for multiplayer exploration");
        }
    }

    private static void validateTerrainFeatures(GameMap map, List<String> violations) {
        long seaHexes = map.getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .count();
        long barriers = map.getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE
                        || hex.getTerrainType() == TerrainType.VOLCANO)
                .count();
        long riverEdges = map.getEdges().stream().filter(edge -> edge.hasRiver()).count();
        if (seaHexes == 0) violations.add("map requires strategic seas");
        if (barriers == 0) violations.add("map requires strategic mountain barriers");
        if (riverEdges == 0) violations.add("map requires strategic rivers");
    }

    private static void validateSpawn(GameMap map, MapSpawn spawn, List<String> violations) {
        Hex center = map.getHex(spawn.row(), spawn.column());
        String label = "spawn " + spawn.index();
        if (center.getTerrainType() != TerrainType.PLAINS || center.getResourceType() != null) {
            violations.add(label + " must use an empty plains hex");
        }
        EnumSet<ResourceType> availableResources = EnumSet.noneOf(ResourceType.class);
        for (Hex hex : HexUtils.getHexesInRadius(spawn.row(), spawn.column(), 2, map.getGrid())) {
            if (hex.getResourceType() != null && hex.getResourceCapacity() > 0) {
                availableResources.add(hex.getResourceType());
            }
        }
        if (!availableResources.containsAll(CORE_RESOURCES)) {
            violations.add(label + " cannot access all four core resources");
        }
        long expansionHexes = HexUtils.getHexesInRadius(spawn.row(), spawn.column(), 5, map.getGrid())
                .stream()
                .filter(hex -> hex.getTerrainType().isBuildableLand())
                .count();
        if (expansionHexes < MINIMUM_EXPANSION_HEXES) {
            violations.add(label + " lacks safe expansion space");
        }
    }

    private static List<Integer> nearestSpawnDistances(PreparedMultiplayerMap preparedMap) {
        GameMap map = preparedMap.gameMap();
        List<Integer> distances = new ArrayList<>();
        Set<String> uniquePairs = new HashSet<>();
        for (MapSpawn origin : preparedMap.spawns()) {
            int nearest = Integer.MAX_VALUE;
            for (MapSpawn destination : preparedMap.spawns()) {
                if (origin.index() == destination.index()) continue;
                String pair = Math.min(origin.index(), destination.index()) + ":"
                        + Math.max(origin.index(), destination.index());
                uniquePairs.add(pair);
                int distance = HexUtils.distance(
                        map,
                        map.getHex(origin.row(), origin.column()),
                        map.getHex(destination.row(), destination.column())
                );
                nearest = Math.min(nearest, distance);
            }
            distances.add(nearest);
        }
        if (uniquePairs.isEmpty()) throw new IllegalArgumentException("at least two spawns are required");
        return distances;
    }
}
