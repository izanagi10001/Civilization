package server.validation;

import model.entity.OwnerId;
import model.resources.ResourceType;

@FunctionalInterface
public interface ResourceBalanceLookup<S> {
    int balance(S state, OwnerId playerId, ResourceType resource);
}
