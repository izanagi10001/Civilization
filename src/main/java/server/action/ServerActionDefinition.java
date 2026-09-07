package server.action;

import server.validation.ActionRejection;
import server.validation.ActionRule;
import server.validation.AuthenticatedAction;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public final class ServerActionDefinition<S> {
    private static final Pattern TOKEN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");
    private final String action;
    private final List<ActionRule<S>> rules;
    private final ActionMutation<S> mutation;

    public ServerActionDefinition(
            String action,
            List<ActionRule<S>> rules,
            ActionMutation<S> mutation
    ) {
        this.action = requireAction(action);
        this.rules = List.copyOf(Objects.requireNonNull(rules, "rules"));
        if (this.rules.stream().anyMatch(Objects::isNull)) {
            throw new NullPointerException("rules cannot contain null");
        }
        this.mutation = Objects.requireNonNull(mutation, "mutation");
    }

    public String action() {
        return action;
    }

    public ServerActionDefinition<S> withFirstRule(ActionRule<S> rule) {
        java.util.ArrayList<ActionRule<S>> combined = new java.util.ArrayList<>();
        combined.add(Objects.requireNonNull(rule, "rule"));
        combined.addAll(rules);
        return new ServerActionDefinition<>(action, combined, mutation);
    }

    Optional<ActionRejection> validate(S state, AuthenticatedAction request) {
        for (ActionRule<S> rule : rules) {
            Optional<ActionRejection> rejection = Objects.requireNonNull(rule.validate(state, request),
                    "validation result");
            if (rejection.isPresent()) return rejection;
        }
        return Optional.empty();
    }

    ActionMutationResult execute(S state, AuthenticatedAction request) {
        return Objects.requireNonNull(mutation.apply(state, request), "mutation result");
    }

    private static String requireAction(String action) {
        String token = Objects.requireNonNull(action, "action").trim();
        if (!TOKEN.matcher(token).matches()) {
            throw new IllegalArgumentException("action must be an uppercase protocol token");
        }
        return token;
    }
}
