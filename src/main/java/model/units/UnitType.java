package model.units;

import model.entity.OwnerId;
import model.buildings.TownHallLevel;
import model.map.Hex;
import model.resources.ResourceType;

import java.util.Map;

public enum UnitType {
    WORKER("Worker", UnitCategory.CIVILIAN, UnitProductionSite.TOWN_HALL, 2, TownHallLevel.BASE_CAMP, Map.of(ResourceType.FOOD, 10)),
    BUILDER("Builder", UnitCategory.CIVILIAN, UnitProductionSite.TOWN_HALL, 3, TownHallLevel.BASE_CAMP, Map.of(ResourceType.WOOD, 15)),
    EXPLORER("Explorer", UnitCategory.CIVILIAN, 4, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.FOOD, 10, ResourceType.WOOD, 5)),
    BORDER_EXPANDER("Border Expander", UnitCategory.CIVILIAN, 5, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.FOOD, 15, ResourceType.WOOD, 20)),
    SWORDSMAN("Swordsman", UnitCategory.MILITARY, 3, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.FOOD, 20, ResourceType.WOOD, 10)),
    ARCHER("Archer", UnitCategory.MILITARY, 4, TownHallLevel.SETTLEMENT,
            Map.of(ResourceType.FOOD, 20, ResourceType.WOOD, 20)),
    CAVALRY("Cavalry", UnitCategory.MILITARY, 4, TownHallLevel.SETTLEMENT,
            Map.of(ResourceType.FOOD, 25, ResourceType.WOOD, 15, ResourceType.IRON, 10)),
    CATAPULT("Catapult", UnitCategory.MILITARY, 5, TownHallLevel.CAPITAL,
            Map.of(ResourceType.WOOD, 30, ResourceType.STONE, 40, ResourceType.IRON, 20)),
    FISHING_BOAT("Fishing Boat", UnitCategory.CIVILIAN, UnitProductionSite.DOCK, 2, TownHallLevel.SETTLEMENT,
            Map.of(ResourceType.WOOD, 20)),
    GALLEY("Galley", UnitCategory.MILITARY, UnitProductionSite.DOCK, 3, TownHallLevel.SETTLEMENT,
            Map.of(ResourceType.WOOD, 35, ResourceType.IRON, 10));

    private final String displayName;
    private final UnitCategory category;
    private final UnitProductionSite productionSite;
    private final int requiredTurns;
    private final TownHallLevel requiredTownHallLevel;
    private final Map<ResourceType, Integer> cost;

    UnitType(String displayName, UnitCategory category, int requiredTurns, TownHallLevel requiredTownHallLevel,
             Map<ResourceType, Integer> cost) {
        this(displayName, category, UnitProductionSite.TOWN_HALL, requiredTurns, requiredTownHallLevel, cost);
    }

    UnitType(String displayName, UnitCategory category, UnitProductionSite productionSite, int requiredTurns,
             TownHallLevel requiredTownHallLevel, Map<ResourceType, Integer> cost) {
        this.displayName = displayName;
        this.category = category;
        this.productionSite = productionSite;
        this.requiredTurns = requiredTurns;
        this.requiredTownHallLevel = requiredTownHallLevel;
        this.cost = Map.copyOf(cost);
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getRequiredTurns() {
        return requiredTurns;
    }

    public UnitCategory getCategory() {
        return category;
    }

    public UnitProductionSite getProductionSite() {
        return productionSite;
    }

    public TownHallLevel getRequiredTownHallLevel() {
        return requiredTownHallLevel;
    }

    public Map<ResourceType, Integer> getCost() {
        return cost;
    }

    public Unit create(OwnerId ownerId, Hex startHex) {
        return switch (this) {
            case WORKER -> new Worker(ownerId, startHex);
            case BUILDER -> new Builder(ownerId, startHex);
            case EXPLORER -> new Explorer(ownerId, startHex);
            case BORDER_EXPANDER -> new BorderExpander(ownerId, startHex);
            case SWORDSMAN -> new Swordsman(ownerId, startHex);
            case ARCHER -> new Archer(ownerId, startHex);
            case CAVALRY -> new Cavalry(ownerId, startHex);
            case CATAPULT -> new Catapult(ownerId, startHex);
            case FISHING_BOAT -> new FishingBoat(ownerId, startHex);
            case GALLEY -> new Galley(ownerId, startHex);
        };
    }
}
