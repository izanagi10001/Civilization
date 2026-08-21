package model.technology.effect;

import model.game.GameState;

import java.io.Serializable;

public interface TechnologyCompletionEffect extends Serializable {
    void apply(GameState state);
}
