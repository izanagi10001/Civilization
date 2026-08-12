package model.buildings;

import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;

import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Building definitions and rules. UI code only selects a type; it never constructs a building. */
public enum BuildingType {
    FARM("Farm", Map.of(ResourceType.WOOD, 10), null,
            hex -> (hex.getTerrainType() == TerrainType.GRASSLAND || hex.getTerrainType() == TerrainType.PLAINS)
                    && hex.getResourceType() == ResourceType.FOOD,
            Farm::new),
    LUMBER_MILL("Lumber Mill", Map.of(ResourceType.STONE, 5), null,
            hex -> hex.getTerrainType() == TerrainType.FOREST,
            LumberMill::new),
    STONE_MINE("Stone Mine", Map.of(ResourceType.WOOD, 15), TechnologyType.STONE_MINE_TECH,
            hex -> hex.getTerrainType() == TerrainType.MOUNTAIN,
            StoneMine::new),
    IRON_MINE("Iron Mine", Map.of(ResourceType.WOOD, 20, ResourceType.STONE, 10), TechnologyType.IRON_MINE_TECH,
            hex -> hex.getTerrainType() == TerrainType.MOUNTAIN && hex.getResourceType() == ResourceType.IRON,
            IronMine::new);

    private final String displayName;
    private final Map<ResourceType, Integer> cost;
    private final TechnologyType requiredTechnology;
    private final Predicate<Hex> terrainRule;
    private final Supplier<Building> factory;

    BuildingType(
            String displayName,
            Map<ResourceType, Integer> cost,
            TechnologyType requiredTechnology,
            Predicate<Hex> terrainRule,
            Supplier<Building> factory
    ) {
        this.displayName = displayName;
        this.cost = cost;
        this.requiredTechnology = requiredTechnology;
        this.terrainRule = terrainRule;
        this.factory = factory;
    }

    public boolean canBuildOn(Hex hex, TechnologyManager technologies) {
        if (hex == null || technologies == null || !terrainRule.test(hex)) {
            return false;
        }
        return requiredTechnology == null || technologies.isUnlocked(requiredTechnology);
    }

    public Building create() {
        return factory.get();
    }

    public String getDisplayName() {
        return displayName;
    }

    public Map<ResourceType, Integer> getCost() {
        return cost;
    }
}
