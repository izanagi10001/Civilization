package model.tribe.relation;

import java.io.Serializable;

public interface TribeRelationState extends Serializable {
    TribeRelationStatus getStatus();
    boolean allowsGift();
    boolean allowsTrade();
    boolean allowsMission();
    boolean allowsWarDeclaration();
    boolean allowsPeaceRequest();
    boolean allowsAllianceRequest();
}
