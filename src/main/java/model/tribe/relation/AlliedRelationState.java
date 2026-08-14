package model.tribe.relation;

import java.io.Serial;

public final class AlliedRelationState implements TribeRelationState {
    @Serial
    private static final long serialVersionUID = 1L;

    @Override public TribeRelationStatus getStatus() { return TribeRelationStatus.ALLIED; }
    @Override public boolean allowsGift() { return true; }
    @Override public boolean allowsTrade() { return true; }
    @Override public boolean allowsMission() { return true; }
    @Override public boolean allowsWarDeclaration() { return true; }
    @Override public boolean allowsPeaceRequest() { return false; }
    @Override public boolean allowsAllianceRequest() { return false; }
}
