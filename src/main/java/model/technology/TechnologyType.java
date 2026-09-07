package model.technology;

import model.buildings.TownHallLevel;
import model.game.GameState;
import model.resources.ResourceType;
import model.technology.effect.DefensiveArchitectureEffect;
import model.technology.effect.NoTechnologyCompletionEffect;
import model.technology.effect.TechnologyCompletionEffect;

import java.util.List;
import java.util.Map;

public enum TechnologyType {
    STONE_MINE_TECH("Stone Mining", 3, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.WOOD, 20)),
    IRON_MINE_TECH("Iron Mining", 4, TownHallLevel.BASE_CAMP,
            Map.of(ResourceType.WOOD, 20, ResourceType.STONE, 15), STONE_MINE_TECH),
    SAILING("Sailing", 4, TownHallLevel.SETTLEMENT,
            Map.of(ResourceType.WOOD, 80)),
    STEEL_TOOLS("Steel Tools", 3, TownHallLevel.SETTLEMENT,
            Map.of(ResourceType.IRON, 40), STONE_MINE_TECH, IRON_MINE_TECH),
    DEFENSIVE_ARCHITECTURE("Defensive Architecture", 4, TownHallLevel.CAPITAL,
            Map.of(ResourceType.STONE, 100), DefensiveArchitectureEffect.INSTANCE);

    private final String displayName;
    private final int requiredTurns;
    private final TownHallLevel requiredTownHallLevel;
    private final Map<ResourceType, Integer> cost;
    private final List<TechnologyType> prerequisites;
    private final TechnologyCompletionEffect completionEffect;

    TechnologyType(String displayName, int requiredTurns, TownHallLevel requiredTownHallLevel,
                   Map<ResourceType, Integer> cost, TechnologyType... prerequisites) {
        this(displayName, requiredTurns, requiredTownHallLevel, cost,
                NoTechnologyCompletionEffect.INSTANCE, prerequisites);
    }

    TechnologyType(String displayName, int requiredTurns, TownHallLevel requiredTownHallLevel,
                   Map<ResourceType, Integer> cost, TechnologyCompletionEffect completionEffect,
                   TechnologyType... prerequisites) {
        this.displayName = displayName;
        this.requiredTurns = requiredTurns;
        this.requiredTownHallLevel = requiredTownHallLevel;
        this.cost = Map.copyOf(cost);
        this.completionEffect = completionEffect;
        this.prerequisites = List.of(prerequisites);
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<TechnologyType> getPrerequisites() {
        return prerequisites;
    }

    public int getRequiredTurns() {
        return requiredTurns;
    }

    public TownHallLevel getRequiredTownHallLevel() {
        return requiredTownHallLevel;
    }

    public Map<ResourceType, Integer> getCost() {
        return cost;
    }

    public void applyCompletionEffect(GameState state) {
        completionEffect.apply(state);
    }
}
