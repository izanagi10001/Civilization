package model.generator;

import model.buildings.BuildingType;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.resources.ResourceType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class StartingAreaResources {
    private static final int RESOURCE_CAPACITY = 500;

    public void ensureAvailable(Hex[][] map, Hex townHex) {
        List<Hex> territory = HexUtils.getNeighbors(townHex.getRow(), townHex.getCol(), map);
        if (territory.size() < 2) throw new IllegalArgumentException("Starting territory is too small");
        Set<Hex> reserved = new HashSet<>();
        reserve(territory, reserved, BuildingType.FARM, TerrainType.GRASSLAND, ResourceType.FOOD);
        reserve(territory, reserved, BuildingType.LUMBER_MILL, TerrainType.FOREST, ResourceType.WOOD);
    }

    private void reserve(List<Hex> territory, Set<Hex> reserved, BuildingType building,
                         TerrainType terrain, ResourceType resource) {
        Hex selected = territory.stream().filter(hex -> !reserved.contains(hex))
                .filter(building::isPlacementValid).findFirst()
                .orElseGet(() -> territory.stream().filter(hex -> !reserved.contains(hex))
                        .filter(hex -> hex.getResourceType() == null || hex.getResourceType() == ResourceType.NONE)
                        .findFirst().orElseGet(() -> territory.stream()
                                .filter(hex -> !reserved.contains(hex)).findFirst().orElseThrow()));
        selected.setTerrainType(terrain);
        selected.setResourceType(resource);
        selected.setResourceCapacity(Math.max(RESOURCE_CAPACITY, selected.getResourceCapacity()));
        reserved.add(selected);
    }
}
