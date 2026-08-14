package model.tribe.relation;

public final class TribeRelationStateFactory {
    private TribeRelationStateFactory() {
    }

    public static TribeRelationState fromScore(int score) {
        return fromScore(score, false);
    }

    public static TribeRelationState fromScore(int score, boolean allianceActive) {
        if (score <= -50) return new EnemyRelationState();
        if (score <= -20) return new DispleasedRelationState();
        if (score <= 19) return new NeutralRelationState();
        if (allianceActive && score >= 70) return new AlliedRelationState();
        return new FriendlyRelationState();
    }
}
