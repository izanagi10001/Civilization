package server.game;

import server.validation.ActionValidationCode;

import java.util.Objects;

public record MoveEvaluation(
        boolean allowed,
        int actionPointCost,
        ActionValidationCode rejectionCode,
        String message
) {
    public MoveEvaluation {
        if (allowed && actionPointCost < 1) throw new IllegalArgumentException("allowed move needs a cost");
        if (!allowed && rejectionCode == null) throw new IllegalArgumentException("rejected move needs a code");
        message = Objects.requireNonNull(message, "message").trim();
        if (message.isEmpty()) throw new IllegalArgumentException("message cannot be blank");
    }

    public static MoveEvaluation allowed(int cost) {
        return new MoveEvaluation(true, cost, null, "Unit can move to the selected hex.");
    }

    public static MoveEvaluation rejected(ActionValidationCode code, String message) {
        return new MoveEvaluation(false, 0, Objects.requireNonNull(code, "code"), message);
    }
}
