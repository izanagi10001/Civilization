package util.save;

import model.game.GameState;

import java.util.Optional;

public record LoadOperationResult(
        boolean successful,
        String message,
        GameState gameState,
        SaveSlotInfo slotInfo,
        boolean recoveredFromBackup
) {
    public LoadOperationResult {
        message = message == null ? "" : message;
    }

    public Optional<GameState> getGameState() {
        return Optional.ofNullable(gameState);
    }

    public static LoadOperationResult success(GameState state, SaveSlotInfo slotInfo, boolean recoveredFromBackup) {
        return new LoadOperationResult(true, "Game loaded successfully", state, slotInfo, recoveredFromBackup);
    }

    public static LoadOperationResult failure(String message, SaveSlotInfo slotInfo) {
        return new LoadOperationResult(false, message, null, slotInfo, false);
    }
}
