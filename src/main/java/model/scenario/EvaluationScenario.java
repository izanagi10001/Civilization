package model.scenario;

import java.io.Serializable;
import java.util.List;

public enum EvaluationScenario implements Serializable {
    COMBAT_COMMAND(
            "Combat Command",
            "A compact frontline with a protected hostile stack, ranged support, and a siege unit.",
            List.of(
                    "Select the Swordsman or Archer stack beside the enemy.",
                    "Choose Attack, then target the protected hostile hex.",
                    "Compare unit dice, wall defense, damage routing, and defeated units."
            )
    ),
    DIPLOMATIC_CROSSROADS(
            "Diplomatic Crossroads",
            "Five discovered tribes demonstrate relations, missions, trade restrictions, war, and alliance rules.",
            List.of(
                    "Open Tribes and compare every relationship state.",
                    "Accept the Farmer mission and inspect its exact delivery requirement.",
                    "Trade with a friendly tribe, the Bazaar, or the claimed Trading Post."
            )
    ),
    RESILIENT_EMPIRE(
            "Resilient Empire",
            "A developed summer settlement demonstrates borders, roads, walls, production, happiness, and disaster history.",
            List.of(
                    "Inspect the territory perimeter and developed resource hexes.",
                    "Open Events to review the season transition and visible flood.",
                    "End a Turn to observe production, upkeep, autosave, and live HUD updates."
            )
    );

    private final String displayName;
    private final String description;
    private final List<String> objectives;

    EvaluationScenario(String displayName, String description, List<String> objectives) {
        this.displayName = displayName;
        this.description = description;
        this.objectives = List.copyOf(objectives);
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getObjectives() {
        return objectives;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
