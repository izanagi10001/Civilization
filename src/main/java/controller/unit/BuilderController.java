package controller.unit;
import model.buildings.Building;
import model.buildings.BuildingType;
import model.buildings.TownHallLevel;
import model.map.Hex;
import model.resources.Treasury;
import model.resources.ResourceType;
import model.units.Builder;
import model.game.GameState;

import java.util.Map;
import java.util.stream.Collectors;

public class BuilderController {
    private final GameState state;

    public BuilderController() {
        this(null);
    }

    public BuilderController(GameState state) {
        this.state = state;
    }

    public boolean constructBuilding(Builder builder, BuildingType type, Treasury treasury,
                                     model.technology.TechnologyManager technologies, int actionPointCost) {
        return constructBuilding(builder, type, treasury, technologies, TownHallLevel.BASE_CAMP, actionPointCost);
    }

    public boolean constructBuilding(Builder builder, BuildingType type, Treasury treasury,
                                     model.technology.TechnologyManager technologies,
                                     TownHallLevel townHallLevel, int actionPointCost) {
        BuildingAvailability availability = evaluateAvailability(builder, type, treasury, technologies,
                townHallLevel, actionPointCost);
        if (!availability.available() || !treasury.spend(type.getCost())) return false;
        Hex target = builder.getCurrentHex();
        Building building = type.create(builder.getOwnerId());
        if (!building.placeOn(target)) {
            treasury.refund(type.getCost());
            return false;
        }
        builder.build(actionPointCost);
        if (state != null) state.purgeDeadUnits();
        return true;
    }

    public BuildingAvailability getBuildAvailability(Builder builder, BuildingType type) {
        if (state == null) return BuildingAvailability.unavailable("Game state is unavailable");
        return evaluateAvailability(
                builder,
                type,
                state.getPlayerTownHall().getTreasury(),
                state.getPlayerTownHall().getTechnologyManager(),
                state.getPlayerTownHall().getLevel(),
                1
        );
    }

    private BuildingAvailability evaluateAvailability(
            Builder builder,
            BuildingType type,
            Treasury treasury,
            model.technology.TechnologyManager technologies,
            TownHallLevel townHallLevel,
            int actionPointCost
    ) {
        if (builder == null || type == null || treasury == null || technologies == null || townHallLevel == null) {
            return BuildingAvailability.unavailable("Construction context is incomplete");
        }
        if (actionPointCost <= 0) return BuildingAvailability.unavailable("Action Point cost must be positive");
        if (state != null && !state.isPlayerOwned(builder)) {
            return BuildingAvailability.unavailable("Only your Builder can construct here");
        }
        Hex target = builder.getCurrentHex();
        if (target == null) return BuildingAvailability.unavailable("Builder is not placed on the map");
        if (target.getBuilding() != null) return BuildingAvailability.unavailable("This hex already has a building");
        if (!target.isInsideBorder()) return BuildingAvailability.unavailable("This hex is outside your territory");
        if (state != null && !state.isPlayerAllowedToUse(target)) {
            return BuildingAvailability.unavailable("A neutral tribe controls this area");
        }
        if (!builder.canBuild(actionPointCost)) {
            if (builder.getCharges() <= 0) return BuildingAvailability.unavailable("Builder has no charges remaining");
            return BuildingAvailability.unavailable("Builder needs " + actionPointCost + " Action Point(s)");
        }
        if (!townHallLevel.meets(type.getRequiredTownHallLevel())) {
            return BuildingAvailability.unavailable(type.getRequiredTownHallLevel().getDisplayName() + " is required");
        }
        if (type.getRequiredTechnology() != null
                && !technologies.isUnlocked(type.getRequiredTechnology())) {
            return BuildingAvailability.unavailable("Research "
                    + type.getRequiredTechnology().getDisplayName() + " first");
        }
        if (!type.isPlacementValid(target)) {
            return BuildingAvailability.unavailable(type.getPlacementRequirement());
        }
        if (!treasury.canAfford(type.getCost())) {
            return BuildingAvailability.unavailable("Not enough resources. Cost: " + formatCost(type.getCost()));
        }
        return BuildingAvailability.available("Build " + type.getDisplayName() + ". Cost: "
                + formatCost(type.getCost()));
    }

    private String formatCost(Map<ResourceType, Integer> cost) {
        return cost.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getValue() + " " + displayName(entry.getKey()))
                .collect(Collectors.joining(", "));
    }

    private String displayName(ResourceType type) {
        String value = type.name().toLowerCase();
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
