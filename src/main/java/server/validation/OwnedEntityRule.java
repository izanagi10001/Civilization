package server.validation;

import model.entity.OwnerId;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class OwnedEntityRule<S> implements ActionRule<S> {
    private final String argumentName;
    private final EntityOwnerLookup<S> ownerLookup;

    public OwnedEntityRule(String argumentName, EntityOwnerLookup<S> ownerLookup) {
        this.argumentName = requireArgumentName(argumentName);
        this.ownerLookup = Objects.requireNonNull(ownerLookup, "ownerLookup");
    }

    @Override
    public Optional<ActionRejection> validate(S state, AuthenticatedAction action) {
        Optional<String> entityId = action.argument(argumentName);
        if (entityId.isEmpty()) {
            return Optional.of(new ActionRejection(ActionValidationCode.INVALID_ARGUMENT,
                    "Required argument is missing: " + argumentName,
                    Map.of("argument", argumentName)));
        }
        Optional<OwnerId> owner = Objects.requireNonNull(ownerLookup.findOwner(state, entityId.orElseThrow()),
                "owner lookup result");
        if (owner.isEmpty()) {
            return Optional.of(new ActionRejection(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The selected entity does not exist.",
                    Map.of("argument", argumentName, "entityId", entityId.orElseThrow())));
        }
        if (!owner.orElseThrow().equals(action.playerId())) {
            return Optional.of(new ActionRejection(ActionValidationCode.NOT_OWNER,
                    "The selected entity does not belong to the authenticated player.",
                    Map.of("argument", argumentName, "entityId", entityId.orElseThrow())));
        }
        return Optional.empty();
    }

    private static String requireArgumentName(String name) {
        String value = Objects.requireNonNull(name, "argumentName").trim();
        if (value.isEmpty()) throw new IllegalArgumentException("argumentName cannot be blank");
        return value;
    }
}
