package server.action;

public sealed interface ActionDecision permits ActionAccepted, ActionRejected {
    boolean accepted();
}
