package model.save;

import java.io.Serializable;
import java.util.List;

public enum SaveSlot implements Serializable {
    MANUAL_ONE("Manual Slot 1", "manual-1.civsave", false),
    MANUAL_TWO("Manual Slot 2", "manual-2.civsave", false),
    MANUAL_THREE("Manual Slot 3", "manual-3.civsave", false),
    AUTOSAVE("Autosave", "autosave.civsave", true);

    private final String displayName;
    private final String fileName;
    private final boolean automatic;

    SaveSlot(String displayName, String fileName, boolean automatic) {
        this.displayName = displayName;
        this.fileName = fileName;
        this.automatic = automatic;
    }

    public static List<SaveSlot> manualSlots() {
        return List.of(MANUAL_ONE, MANUAL_TWO, MANUAL_THREE);
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getFileName() {
        return fileName;
    }

    public boolean isAutomatic() {
        return automatic;
    }
}
