package controller.turn.system;

import controller.turn.TurnContext;
import controller.turn.TurnEventListener;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.save.SaveSlot;
import util.save.GameSaveService;
import util.save.SaveOperationResult;

import java.util.Objects;

public final class AutosaveSystem implements TurnEventListener {
    private final GameSaveService saveService;

    public AutosaveSystem(GameSaveService saveService) {
        this.saveService = Objects.requireNonNull(saveService, "saveService");
    }

    @Override
    public void onTurnEvent(TurnContext context) {
        SaveOperationResult result = saveService.save(SaveSlot.AUTOSAVE, context.state());
        if (result.successful()) return;
        context.state().getNotificationCenter().publish(new GameNotification(
                context.endingTurn(),
                NotificationType.SAVE_FAILED,
                "Autosave failed: " + result.message()
        ));
    }
}
