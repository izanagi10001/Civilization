package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.climate.DisasterEvent;
import model.disaster.BearBehaviorService;
import model.disaster.NaturalDisasterResolver;
import model.notification.GameNotification;
import model.notification.NotificationType;

public final class SeasonAndDisasterSystem implements TurnEventListener {
    public static final double DISASTER_PROBABILITY = 0.05;

    private final NaturalDisasterResolver disasterResolver = new NaturalDisasterResolver();
    private final BearBehaviorService bearBehaviorService = new BearBehaviorService();

    @Override
    public void onTurnEvent(TurnContext context) {
        var state = context.state();
        if (!state.getClimateState().beginTurnProcessing(context.endingTurn())) return;
        bearBehaviorService.process(state);
        if (state.getClimateState().canRollDisaster(context.endingTurn())
                && state.getRandomSource().chance(DISASTER_PROBABILITY)) {
            disasterResolver.triggerRandomEligible(state, context.endingTurn()).ifPresent(event -> {
                state.getClimateState().recordDisaster(event);
                publishDisaster(state, event);
            });
        }
        if (state.getClimateState().advanceSeasonAfter(context.endingTurn())) {
            state.getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                    NotificationType.SEASON_CHANGED,
                    state.getClimateState().getSeason().getDisplayName() + " has begun."));
        }
    }

    private void publishDisaster(model.game.GameState state, DisasterEvent event) {
        String message = event.visibleToPlayer()
                ? event.type().getDisplayName() + " struck near hex "
                + event.center().row() + ", " + event.center().column() + "."
                : "A " + event.type().getDisplayName() + " occurred in unexplored territory.";
        state.getNotificationCenter().publish(new GameNotification(event.turn(),
                NotificationType.NATURAL_DISASTER, message));
    }
}
