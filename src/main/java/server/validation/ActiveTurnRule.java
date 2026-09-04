package server.validation;

import model.entity.OwnerId;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class ActiveTurnRule<S> implements ActionRule<S> {
    private final Function<S, OwnerId> activePlayerLookup;

    public ActiveTurnRule(Function<S, OwnerId> activePlayerLookup) {
        this.activePlayerLookup = Objects.requireNonNull(activePlayerLookup, "activePlayerLookup");
    }

    @Override
    public Optional<ActionRejection> validate(S state, AuthenticatedAction action) {
        OwnerId activePlayer = Objects.requireNonNull(activePlayerLookup.apply(state), "active player");
        if (activePlayer.equals(action.playerId())) return Optional.empty();
        return Optional.of(new ActionRejection(ActionValidationCode.NOT_ACTIVE_PLAYER,
                "It is not your turn.", Map.of("activePlayerId", activePlayer.toString())));
    }
}
