package model.tribe.mission;

public enum MissionStatus {
    AVAILABLE("Available"),
    ACTIVE("Active"),
    READY_TO_TURN_IN("Ready to turn in"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled");

    private final String displayName;

    MissionStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
