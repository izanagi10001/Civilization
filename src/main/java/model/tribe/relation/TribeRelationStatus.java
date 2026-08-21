package model.tribe.relation;

public enum TribeRelationStatus {
    ENEMY("Enemy"),
    DISPLEASED("Displeased"),
    NEUTRAL("Neutral"),
    FRIENDLY("Friendly"),
    ALLIED("Allied");

    private final String displayName;

    TribeRelationStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
