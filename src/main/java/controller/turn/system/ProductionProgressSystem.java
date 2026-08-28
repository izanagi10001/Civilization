package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.production.ProductionCommand;
import model.production.ProductionCommandStatus;
import model.production.ProductionCommandType;

public final class ProductionProgressSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        if (context.state().getPlayerTownHall().isOperationalAt(context.endingTurn())) {
            ProductionCommand command = context.state().getPlayerTownHall().getProductionQueue()
                    .getActiveCommand().orElse(null);
            context.state().getPlayerTownHall().progressProduction(context.state());
            if (command != null && command.getStatus() == ProductionCommandStatus.COMPLETED) {
                String location = command.getType() == ProductionCommandType.UNIT
                        ? " Select the new unit near Town Hall." : "";
                context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                        NotificationType.PRODUCTION_COMPLETED, command.getName() + " completed." + location));
            }
        }
    }
}
