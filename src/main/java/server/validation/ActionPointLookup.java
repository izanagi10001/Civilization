package server.validation;

@FunctionalInterface
public interface ActionPointLookup<S> {
    int availableActionPoints(S state, String entityId);
}
