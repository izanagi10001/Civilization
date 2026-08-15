package util.save;

import model.game.GameState;
import model.save.SaveSlot;

public interface GameSaveService {
    SaveOperationResult save(SaveSlot slot, GameState state);
}
