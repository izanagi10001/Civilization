package server.validation;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

public final class PermissionRule<S> implements ActionRule<S> {
    private final BiPredicate<S, AuthenticatedAction> permission;
    private final String denialMessage;
    private final Map<String, String> denialDetails;

    public PermissionRule(BiPredicate<S, AuthenticatedAction> permission, String denialMessage) {
        this(permission, denialMessage, Map.of());
    }

    public PermissionRule(
            BiPredicate<S, AuthenticatedAction> permission,
            String denialMessage,
            Map<String, String> denialDetails
    ) {
        this.permission = Objects.requireNonNull(permission, "permission");
        this.denialMessage = Objects.requireNonNull(denialMessage, "denialMessage").trim();
        if (this.denialMessage.isEmpty()) throw new IllegalArgumentException("denialMessage cannot be blank");
        this.denialDetails = Map.copyOf(Objects.requireNonNull(denialDetails, "denialDetails"));
    }

    @Override
    public Optional<ActionRejection> validate(S state, AuthenticatedAction action) {
        return permission.test(state, action)
                ? Optional.empty()
                : Optional.of(new ActionRejection(ActionValidationCode.ACTION_NOT_PERMITTED,
                denialMessage, denialDetails));
    }
}
