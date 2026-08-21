package model.tribe.relation;

import java.io.Serial;

public final class EnemyRelationState implements TribeRelationState {
    @Serial
    private static final long serialVersionUID = 1L;

    @Override public TribeRelationStatus getStatus() { return TribeRelationStatus.ENEMY; }
    @Override public boolean allowsGift() { return false; }
    @Override public boolean allowsTrade() { return false; }
    @Override public boolean allowsMission() { return false; }
    @Override public boolean allowsWarDeclaration() { return false; }
    @Override public boolean allowsPeaceRequest() { return true; }
    @Override public boolean allowsAllianceRequest() { return false; }
}
