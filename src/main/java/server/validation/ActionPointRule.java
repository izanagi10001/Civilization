package server.validation;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ActionPointRule<S> implements ActionRule<S> {
    private final String argumentName;
    private final int requiredActionPoints;
    private final ActionPointLookup<S> actionPointLookup;

    public ActionPointRule(
            String argumentName,
            int requiredActionPoints,
            ActionPointLookup<S> actionPointLookup
    ) {
        this.argumentName = Objects.requireNonNull(argumentName, "argumentName").trim();
        if (this.argumentName.isEmpty()) throw new IllegalArgumentException("argumentName cannot be blank");
        if (requiredActionPoints < 1) {
            throw new IllegalArgumentException("requiredActionPoints must be positive");
        }
        this.requiredActionPoints = requiredActionPoints;
        this.actionPointLookup = Objects.requireNonNull(actionPointLookup, "actionPointLookup");
    }

    @Override
    public Optional<ActionRejection> validate(S state, AuthenticatedAction action) {
        Optional<String> entityId = action.argument(argumentName);
        if (entityId.isEmpty()) {
            return Optional.of(new ActionRejection(ActionValidationCode.INVALID_ARGUMENT,
                    "Required argument is missing: " + argumentName,
                    Map.of("argument", argumentName)));
        }
        int available = actionPointLookup.availableActionPoints(state, entityId.orElseThrow());
        if (available >= requiredActionPoints) return Optional.empty();
        return Optional.of(new ActionRejection(ActionValidationCode.INSUFFICIENT_ACTION_POINTS,
                "The selected entity does not have enough action points.",
                Map.of("required", String.valueOf(requiredActionPoints),
                        "available", String.valueOf(Math.max(0, available)))));
    }
}
