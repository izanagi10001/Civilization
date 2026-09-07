package server.validation;

import model.resources.ResourceType;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ResourceAvailabilityRule<S> implements ActionRule<S> {
    private final Map<ResourceType, Integer> serverCost;
    private final ResourceBalanceLookup<S> balanceLookup;

    public ResourceAvailabilityRule(
            Map<ResourceType, Integer> serverCost,
            ResourceBalanceLookup<S> balanceLookup
    ) {
        Objects.requireNonNull(serverCost, "serverCost");
        EnumMap<ResourceType, Integer> copy = new EnumMap<>(ResourceType.class);
        serverCost.forEach((resource, amount) -> {
            Objects.requireNonNull(resource, "cost resource");
            if (amount == null || amount < 1) throw new IllegalArgumentException("costs must be positive");
            copy.put(resource, amount);
        });
        this.serverCost = Map.copyOf(copy);
        this.balanceLookup = Objects.requireNonNull(balanceLookup, "balanceLookup");
    }

    @Override
    public Optional<ActionRejection> validate(S state, AuthenticatedAction action) {
        Map<String, String> shortages = new LinkedHashMap<>();
        serverCost.forEach((resource, required) -> {
            int available = Math.max(0, balanceLookup.balance(state, action.playerId(), resource));
            if (available < required) shortages.put(resource.name(), available + "/" + required);
        });
        if (shortages.isEmpty()) return Optional.empty();
        return Optional.of(new ActionRejection(ActionValidationCode.INSUFFICIENT_RESOURCES,
                "You do not have enough resources for this action.", shortages));
    }
}
