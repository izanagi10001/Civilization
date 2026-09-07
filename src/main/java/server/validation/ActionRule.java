package server.validation;

import java.util.Optional;

@FunctionalInterface
public interface ActionRule<S> {
    Optional<ActionRejection> validate(S state, AuthenticatedAction action);
}
