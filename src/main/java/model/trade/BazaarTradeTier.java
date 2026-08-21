package model.trade;

public enum BazaarTradeTier {
    LEVEL_ONE("Level 1", 10, 50),
    LEVEL_TWO("Level 2", 100, 60),
    LEVEL_THREE("Level 3", 500, 70);

    private final String displayName;
    private final int offeredAmount;
    private final int ratePercent;

    BazaarTradeTier(String displayName, int offeredAmount, int ratePercent) {
        this.displayName = displayName;
        this.offeredAmount = offeredAmount;
        this.ratePercent = ratePercent;
    }

    public String getDisplayName() { return displayName; }
    public int getOfferedAmount() { return offeredAmount; }
    public int getRatePercent() { return ratePercent; }

    @Override
    public String toString() {
        return displayName + " — Sell " + offeredAmount + " at " + ratePercent + "%";
    }
}
