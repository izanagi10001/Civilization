package controller.turn;

@FunctionalInterface
public interface TurnEventListener {
    void onTurnEvent(TurnContext context);
}
