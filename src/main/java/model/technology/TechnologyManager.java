package model.technology;

import java.util.HashSet;
import java.util.Set;

public class TechnologyManager {

    private Set<TechnologyType> unlockedTechnologies;

    public TechnologyManager() {
        this.unlockedTechnologies = new HashSet<>();
    }

    public void unlockTechnology(TechnologyType type) {
        if (type != null) {
            unlockedTechnologies.add(type);
        }
    }

    public boolean isUnlocked(TechnologyType type) {
        return unlockedTechnologies.contains(type);
    }

    public boolean canResearch(TechnologyType type) {
        if (isUnlocked(type)) {
            return false;
        }

        for (TechnologyType prerequisite : type.getPrerequisites()) {
            if (!isUnlocked(prerequisite)) {
                return false;
            }
        }

        return true;
    }

    public Set<TechnologyType> getUnlockedTechnologies() {
        return unlockedTechnologies;
    }
}