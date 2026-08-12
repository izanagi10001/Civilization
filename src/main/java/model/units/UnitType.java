package model.units;

import model.map.Hex;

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

    public Unit create(Hex startHex) {
        return switch (this) {
            case WORKER -> new Worker(startHex);
            case BUILDER -> new Builder(startHex);
            case EXPLORER -> new Explorer(startHex);
            case BORDER_EXPANDER -> new BorderExpander(startHex);
        };
    }
}
