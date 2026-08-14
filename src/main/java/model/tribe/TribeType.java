package model.tribe;

import model.tribe.mission.MissionType;

public enum TribeType {
    FARMER("Farmer Tribe", 40, 3, MissionType.FOOD_STORAGE_SUPPORT, TribeBehaviorKind.DEFENSIVE,
            "Improves food production while allied."),
    WARRIOR("Warrior Tribe", 70, 5, MissionType.MILITARY_AID, TribeBehaviorKind.AGGRESSIVE,
            "Provides military support while allied."),
    TRADER("Trader Tribe", 40, 3, MissionType.TRADE_ROUTE_CONNECTION, TribeBehaviorKind.DEFENSIVE,
            "Improves trade exchange rates while allied."),
    MOUNTAIN("Mountain Tribe", 40, 3, MissionType.MINING_TOOLS, TribeBehaviorKind.DEFENSIVE,
            "Improves mine output while allied."),
    COASTAL("Coastal Tribe", 40, 3, MissionType.COASTAL_DEVELOPMENT, TribeBehaviorKind.DEFENSIVE,
            "Provides food and Dock construction benefits while allied.");

    private final String displayName;
    private final int campHitPoints;
    private final int guardianCap;
    private final MissionType missionType;
    private final TribeBehaviorKind behaviorKind;
    private final String allianceBenefit;

    TribeType(String displayName, int campHitPoints, int guardianCap, MissionType missionType,
              TribeBehaviorKind behaviorKind, String allianceBenefit) {
        this.displayName = displayName;
        this.campHitPoints = campHitPoints;
        this.guardianCap = guardianCap;
        this.missionType = missionType;
        this.behaviorKind = behaviorKind;
        this.allianceBenefit = allianceBenefit;
    }

    public String getDisplayName() { return displayName; }
    public int getCampHitPoints() { return campHitPoints; }
    public int getGuardianCap() { return guardianCap; }
    public MissionType getMissionType() { return missionType; }
    public TribeBehaviorKind getBehaviorKind() { return behaviorKind; }
    public String getAllianceBenefit() { return allianceBenefit; }
}
