package model.technology;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class TechnologyManager implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Set<TechnologyType> unlockedTechnologies = new HashSet<>();

    public void unlockTechnology(TechnologyType type) {
        if (type != null) unlockedTechnologies.add(type);
    }

    public boolean isUnlocked(TechnologyType type) {
        return unlockedTechnologies.contains(type);
    }

    public boolean canResearch(TechnologyType type) {
        if (type == null || isUnlocked(type)) return false;
        return type.getPrerequisites().stream().allMatch(this::isUnlocked);
    }

    public Set<TechnologyType> getUnlockedTechnologies() {
        return Collections.unmodifiableSet(unlockedTechnologies);
    }
}
