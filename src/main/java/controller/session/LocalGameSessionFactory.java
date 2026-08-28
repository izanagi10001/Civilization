package controller.session;

import controller.GameInitializer;
import controller.scenario.EvaluationScenarioFactory;
import model.game.GameState;
import model.scenario.EvaluationScenario;
import util.save.GameSaveService;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

public final class LocalGameSessionFactory {
    private final GameSaveService saves;
    private final Supplier<GameState> newGame;
    private final Function<EvaluationScenario, GameState> scenarios;

    public LocalGameSessionFactory(GameSaveService saves) {
        this(saves, new GameInitializer()::setupNewGame, new EvaluationScenarioFactory()::create);
    }

    LocalGameSessionFactory(GameSaveService saves, Supplier<GameState> newGame,
                            Function<EvaluationScenario, GameState> scenarios) {
        this.saves = Objects.requireNonNull(saves, "saves");
        this.newGame = Objects.requireNonNull(newGame, "newGame");
        this.scenarios = Objects.requireNonNull(scenarios, "scenarios");
    }

    public LocalGameSession newGame() {
        return resume(newGame.get());
    }

    public LocalGameSession newScenario(EvaluationScenario scenario) {
        return resume(scenarios.apply(Objects.requireNonNull(scenario, "scenario")));
    }

    public LocalGameSession resume(GameState state) {
        return new LocalGameSession(Objects.requireNonNull(state, "state"), saves);
    }
}
