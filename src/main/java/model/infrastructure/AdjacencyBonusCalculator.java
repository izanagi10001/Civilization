package model.infrastructure;

import model.buildings.Building;
import model.buildings.Farm;
import model.buildings.IronMine;
import model.buildings.LumberMill;
import model.buildings.StoneMine;
import model.entity.OwnerId;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.resources.ResourceType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class AdjacencyBonusCalculator {
    public Map<ResourceType, Integer> calculate(GameMap gameMap, OwnerId ownerId) {
        Objects.requireNonNull(gameMap, "gameMap");
        Objects.requireNonNull(ownerId, "ownerId");
        Map<ResourceType, Integer> bonuses = new EnumMap<>(ResourceType.class);
        for (var edge : gameMap.getEdges()) {
            if (isOwnedActiveFarm(edge.getFirstHex().getBuilding(), ownerId)
                    && isOwnedActiveFarm(edge.getSecondHex().getBuilding(), ownerId)) {
                bonuses.merge(ResourceType.FOOD, 1, Integer::sum);
            }
        }
        for (Hex hex : gameMap.getAllHexes()) {
            Building building = hex.getBuilding();
            if (building == null || !building.isActive() || !building.isOwnedBy(ownerId)) continue;
            if (building instanceof LumberMill && hasAdjacentSea(gameMap, hex)) {
                bonuses.merge(ResourceType.WOOD, 2, Integer::sum);
            }
            if (building instanceof StoneMine && hasDeepMountainAdjacency(gameMap, hex)) {
                bonuses.merge(ResourceType.STONE, 1, Integer::sum);
            }
            if (building instanceof IronMine && hasDeepMountainAdjacency(gameMap, hex)) {
                bonuses.merge(ResourceType.IRON, 1, Integer::sum);
            }
        }
        return Map.copyOf(bonuses);
    }

    private boolean isOwnedActiveFarm(Building building, OwnerId ownerId) {
        return building instanceof Farm && building.isActive() && building.isOwnedBy(ownerId);
    }

    private boolean hasAdjacentSea(GameMap gameMap, Hex hex) {
        return HexUtils.getNeighbors(hex.getRow(), hex.getCol(), gameMap.getGrid()).stream()
                .anyMatch(neighbor -> neighbor.getTerrainType() == TerrainType.SEA);
    }

    private boolean hasDeepMountainAdjacency(GameMap gameMap, Hex hex) {
        return HexUtils.getNeighbors(hex.getRow(), hex.getCol(), gameMap.getGrid()).stream()
                .filter(neighbor -> neighbor.getTerrainType() == TerrainType.MOUNTAIN
                        || neighbor.getTerrainType() == TerrainType.MOUNTAIN_RANGE)
                .count() >= 2;
    }
}
