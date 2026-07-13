package model.units;

public enum UnitType {
    WORKER(2),
    BUILDER(3),
    EXPLORER(4),
    BORDER_EXPANDER(5);

    private final int requiredTurns;

    UnitType(int requiredTurns) {
        this.requiredTurns = requiredTurns;
    }

    public int getRequiredTurns() {
        return requiredTurns;
    }
}