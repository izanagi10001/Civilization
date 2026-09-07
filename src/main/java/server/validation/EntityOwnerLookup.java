package server.validation;

import model.entity.OwnerId;

import java.util.Optional;

@FunctionalInterface
public interface EntityOwnerLookup<S> {
    Optional<OwnerId> findOwner(S state, String entityId);
}
