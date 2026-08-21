package model.tribe.relation;

import java.io.Serial;

public final class NeutralRelationState implements TribeRelationState {
    @Serial
    private static final long serialVersionUID = 1L;

    @Override public TribeRelationStatus getStatus() { return TribeRelationStatus.NEUTRAL; }
    @Override public boolean allowsGift() { return true; }
    @Override public boolean allowsTrade() { return false; }
    @Override public boolean allowsMission() { return false; }
    @Override public boolean allowsWarDeclaration() { return true; }
    @Override public boolean allowsPeaceRequest() { return false; }
    @Override public boolean allowsAllianceRequest() { return false; }
}
