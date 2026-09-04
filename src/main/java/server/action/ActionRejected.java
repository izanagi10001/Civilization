package server.action;

import server.validation.ActionRejection;

import java.util.Objects;

public record ActionRejected(ActionRejection rejection) implements ActionDecision {
    public ActionRejected {
        Objects.requireNonNull(rejection, "rejection");
    }

    @Override
    public boolean accepted() {
        return false;
    }
}
