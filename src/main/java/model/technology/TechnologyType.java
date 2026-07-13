package model.technology;

import java.util.Arrays;
import java.util.List;

public enum TechnologyType {

    STORAGE_UPGRADE_1(),
    STORAGE_UPGRADE_2(STORAGE_UPGRADE_1),
    STONE_MINE_TECH(),
    IRON_MINE_TECH(STONE_MINE_TECH),
    PROFESSIONAL_TOOLS_TECH(STONE_MINE_TECH, IRON_MINE_TECH),
    SETTLEMENT_TECH();

    private final List<TechnologyType> prerequisites;

    TechnologyType(TechnologyType... prerequisites) {
        this.prerequisites = Arrays.asList(prerequisites);
    }

    public List<TechnologyType> getPrerequisites() {
        return prerequisites;
    }
}