package model.technology;

import java.util.Arrays;
import java.util.List;

public enum TechnologyType {

    STORAGE_UPGRADE_1(3),
    STORAGE_UPGRADE_2(5, STORAGE_UPGRADE_1),
    STONE_MINE_TECH(3),
    IRON_MINE_TECH(5, STONE_MINE_TECH),
    PROFESSIONAL_TOOLS_TECH(7, STONE_MINE_TECH, IRON_MINE_TECH),
    SETTLEMENT_TECH(5);

    private final int requiredTurns;
    private final List<TechnologyType> prerequisites;

    TechnologyType(int requiredTurns, TechnologyType... prerequisites) {
        this.requiredTurns = requiredTurns;
        this.prerequisites = Arrays.asList(prerequisites);
    }

    public List<TechnologyType> getPrerequisites() {
        return prerequisites;
    }

    public int getRequiredTurns() {
        return requiredTurns;
    }
}
