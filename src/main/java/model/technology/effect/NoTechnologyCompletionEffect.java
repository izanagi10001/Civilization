package model.technology.effect;

import model.game.GameState;

public enum NoTechnologyCompletionEffect implements TechnologyCompletionEffect {
    INSTANCE;

    @Override
    public void apply(GameState state) {
    }
}
