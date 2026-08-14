package model.climate;

import java.io.Serializable;

public enum DisasterType implements Serializable {
    EARTHQUAKE("Earthquake"),
    FLOOD("Flood"),
    BEAR_ATTACK("Bear Attack");

    private final String displayName;

    DisasterType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
