package model.climate;

import java.io.Serializable;

public enum DisasterType implements Serializable {
    EARTHQUAKE("Earthquake"),
    FLOOD("Flood"),
    BEAR_ATTACK("Bear Attack"),
    TSUNAMI("Tsunami"),
    VOLCANIC_ERUPTION("Volcanic Eruption"),
    TORNADO("Tornado"),
    AVALANCHE("Avalanche"),
    SEA_STORM("Sea Storm");

    private final String displayName;

    DisasterType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
