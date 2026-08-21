package model.technology;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public final class TechnologyManager implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Set<TechnologyType> unlockedTechnologies = EnumSet.noneOf(TechnologyType.class);

    public static final double BASE_MINE_EFFICIENCY = 1.0;
    public static final double STEEL_TOOLS_MINE_EFFICIENCY = 1.5;

    public void unlockTechnology(TechnologyType type) {
        if (type != null) unlockedTechnologies.add(type);
    }

    public boolean isUnlocked(TechnologyType type) {
        return unlockedTechnologies.contains(type);
    }

    public boolean hasPrerequisitesFor(TechnologyType type) {
        return type != null && type.getPrerequisites().stream().allMatch(this::isUnlocked);
    }

    public Set<TechnologyType> getUnlockedTechnologies() {
        return Collections.unmodifiableSet(unlockedTechnologies);
    }

    public double getMineEfficiencyMultiplier() {
        return isUnlocked(TechnologyType.STEEL_TOOLS)
                ? STEEL_TOOLS_MINE_EFFICIENCY
                : BASE_MINE_EFFICIENCY;
    }
}
