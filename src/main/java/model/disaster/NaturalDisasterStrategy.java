package model.disaster;

import model.climate.DisasterEvent;
import model.game.GameState;

import java.util.Optional;

public interface NaturalDisasterStrategy {
    boolean canOccur(GameState state, int turn);

    Optional<DisasterEvent> trigger(GameState state, int turn);
}
