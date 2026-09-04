package server.action;

import server.validation.AuthenticatedAction;

@FunctionalInterface
public interface ActionMutation<S> {
    ActionMutationResult apply(S state, AuthenticatedAction action);
}
