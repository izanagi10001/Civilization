package model.production;

import model.game.GameState;
import model.resources.ResourceType;

import java.io.Serializable;
import java.util.Map;
import java.util.Optional;

public interface ProductionCommand extends Serializable {
    ProductionCommandType getType();
    String getName();
    int getTotalTurns();
    int getTurnsRemaining();
    Map<ResourceType, Integer> getCost();
    ProductionCommandStatus getStatus();
    Optional<String> getStartFailure(GameState state);
    boolean start(GameState state);
    void progress(GameState state);
    boolean cancel();
}
