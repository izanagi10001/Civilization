package model.tribe.behavior;

import model.game.GameState;
import model.tribe.Tribe;

import java.io.Serializable;

public interface TribeBehaviorStrategy extends Serializable {
    TribeTurnAction execute(Tribe tribe, GameState state, int endingTurn);
}
