package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.production.ProductionCommand;
import model.production.ProductionCommandStatus;
import model.production.ProductionCommandType;

import java.util.List;

public final class ProductionProgressSystem implements TurnEventListener {
    @Override
    public void onTurnEvent(TurnContext context) {
        if (context.state().getPlayerTownHall().isOperationalAt(context.endingTurn())) {
            List<ProductionCommand> commands = context.state().getPlayerTownHall().getProductionQueue()
                    .getActiveCommands();
            context.state().getPlayerTownHall().progressProduction(context.state());
            for (ProductionCommand command : commands) {
                if (command.getStatus() != ProductionCommandStatus.COMPLETED) continue;
                String location = command.getType() == ProductionCommandType.UNIT
                        ? " Select the new unit near Town Hall." : "";
                context.state().getNotificationCenter().publish(new GameNotification(context.endingTurn(),
                        NotificationType.PRODUCTION_COMPLETED, command.getName() + " completed." + location));
            }
        }
    }
}
