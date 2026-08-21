package model.tribe.behavior;

import model.tribe.TribeBehaviorKind;

public final class TribeBehaviorStrategyFactory {
    private TribeBehaviorStrategyFactory() {
    }

    public static TribeBehaviorStrategy create(TribeBehaviorKind kind) {
        return switch (kind) {
            case DEFENSIVE -> new DefensiveTribeBehaviorStrategy();
            case AGGRESSIVE -> new AggressiveTribeBehaviorStrategy();
        };
    }
}
