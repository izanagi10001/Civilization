package model.buildings;

import model.entity.OwnerId;
import model.map.Hex;
import model.map.TerrainType;
import model.resources.ResourceType;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;

import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Building definitions and rules. UI code only selects a type; it never constructs a building. */
public enum BuildingType {
    FARM("Farm", "Requires Food on Grassland or Plains", Map.of(ResourceType.WOOD, 10), TownHallLevel.BASE_CAMP, null,
            hex -> (hex.getTerrainType() == TerrainType.GRASSLAND || hex.getTerrainType() == TerrainType.PLAINS)
                    && hex.getResourceType() == ResourceType.FOOD,
            Farm::new),
    LUMBER_MILL("Lumber Mill", "Requires Wood on a Forest hex", Map.of(ResourceType.STONE, 5), TownHallLevel.BASE_CAMP, null,
            hex -> hex.getTerrainType() == TerrainType.FOREST && hex.getResourceType() == ResourceType.WOOD,
            LumberMill::new),
    STONE_MINE("Stone Mine", "Requires Stone on a Mountain hex", Map.of(ResourceType.WOOD, 15), TownHallLevel.BASE_CAMP,
            TechnologyType.STONE_MINE_TECH,
            hex -> hex.getTerrainType() == TerrainType.MOUNTAIN && hex.getResourceType() == ResourceType.STONE,
            StoneMine::new),
    IRON_MINE("Iron Mine", "Requires Iron on a Mountain hex", Map.of(ResourceType.WOOD, 20, ResourceType.STONE, 10), TownHallLevel.BASE_CAMP,
            TechnologyType.IRON_MINE_TECH,
            hex -> hex.getTerrainType() == TerrainType.MOUNTAIN && hex.getResourceType() == ResourceType.IRON,
            IronMine::new),
    STABLE("Stable", "Requires a Plains hex", Map.of(ResourceType.WOOD, 30, ResourceType.STONE, 20), TownHallLevel.SETTLEMENT, null,
            hex -> hex.getTerrainType() == TerrainType.PLAINS,
            Stable::new),
    BAZAAR("Bazaar", "Requires Grassland or Plains", Map.of(ResourceType.WOOD, 40, ResourceType.STONE, 20), TownHallLevel.SETTLEMENT, null,
            hex -> hex.getTerrainType() == TerrainType.PLAINS || hex.getTerrainType() == TerrainType.GRASSLAND,
            Bazaar::new),
    MONUMENT("Monument", "Requires a Plains hex", Map.of(ResourceType.WOOD, 20, ResourceType.STONE, 25), TownHallLevel.BASE_CAMP, null,
            hex -> hex.getTerrainType() == TerrainType.PLAINS,
            Monument::new),
    DOCK("Dock", "Requires a Coast hex", Map.of(ResourceType.WOOD, 25, ResourceType.STONE, 15), TownHallLevel.SETTLEMENT, null,
            hex -> hex.getTerrainType() == TerrainType.COAST,
            Dock::new);

    private final String displayName;
    private final String placementRequirement;
    private final Map<ResourceType, Integer> cost;
    private final TownHallLevel requiredTownHallLevel;
    private final TechnologyType requiredTechnology;
    private final Predicate<Hex> terrainRule;
    private final Function<OwnerId, Building> factory;

    BuildingType(
            String displayName,
            String placementRequirement,
            Map<ResourceType, Integer> cost,
            TownHallLevel requiredTownHallLevel,
            TechnologyType requiredTechnology,
            Predicate<Hex> terrainRule,
            Function<OwnerId, Building> factory
    ) {
        this.displayName = displayName;
        this.placementRequirement = placementRequirement;
        this.cost = cost;
        this.requiredTownHallLevel = requiredTownHallLevel;
        this.requiredTechnology = requiredTechnology;
        this.terrainRule = terrainRule;
        this.factory = factory;
    }

    public boolean canBuildOn(Hex hex, TechnologyManager technologies) {
        return canBuildOn(hex, technologies, TownHallLevel.BASE_CAMP);
    }

    public boolean canBuildOn(Hex hex, TechnologyManager technologies, TownHallLevel townHallLevel) {
        if (hex == null || technologies == null || !isPlacementValid(hex)) {
            return false;
        }
        if (townHallLevel == null || !townHallLevel.meets(requiredTownHallLevel)) return false;
        return requiredTechnology == null || technologies.isUnlocked(requiredTechnology);
    }

    public Building create(OwnerId ownerId) {
        return factory.apply(ownerId);
    }

    public boolean isPlacementValid(Hex hex) {
        return hex != null && terrainRule.test(hex);
    }

    public String getDisplayName() {
        return displayName;
    }

    public Map<ResourceType, Integer> getCost() {
        return cost;
    }

    public TownHallLevel getRequiredTownHallLevel() {
        return requiredTownHallLevel;
    }

    public TechnologyType getRequiredTechnology() {
        return requiredTechnology;
    }

    public String getPlacementRequirement() {
        return placementRequirement;
    }
}
