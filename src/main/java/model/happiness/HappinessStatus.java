package model.happiness;

import java.io.Serializable;

public enum HappinessStatus implements Serializable {
    GOLDEN_AGE("Golden Age", 0) {
        @Override
        public int adjustProduction(int production) {
            return (int) Math.floor(production * 1.10);
        }
    },
    CONTENT("Content", 0),
    UNREST("Unrest", 0) {
        @Override
        public int adjustProduction(int production) {
            return Math.max(0, production - 1);
        }
    },
    REBELLION("Rebellion", 1) {
        @Override
        public int adjustProduction(int production) {
            return Math.max(0, production - 1);
        }
    };

    private final String displayName;
    private final int actionPointPenalty;

    HappinessStatus(String displayName, int actionPointPenalty) {
        this.displayName = displayName;
        this.actionPointPenalty = actionPointPenalty;
    }

    public int adjustProduction(int production) {
        return Math.max(0, production);
    }

    public int getActionPointPenalty() {
        return actionPointPenalty;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static HappinessStatus fromScore(int score) {
        if (score >= 3) return GOLDEN_AGE;
        if (score >= -2) return CONTENT;
        if (score >= -4) return UNREST;
        return REBELLION;
    }
}
