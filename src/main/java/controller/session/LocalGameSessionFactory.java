package controller.session;

import controller.GameInitializer;
import controller.scenario.EvaluationScenarioFactory;
import model.game.GameState;
import model.scenario.EvaluationScenario;
import model.editor.MapDesign;
import util.save.GameSaveService;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

public final class LocalGameSessionFactory {
    private final GameSaveService saves;
    private final Supplier<GameState> newGame;
    private final Function<EvaluationScenario, GameState> scenarios;
    private final Function<MapDesign, GameState> editedMaps;

    public LocalGameSessionFactory(GameSaveService saves) {
        GameInitializer initializer = new GameInitializer();
        this.saves = Objects.requireNonNull(saves, "saves");
        this.newGame = initializer::setupNewGame;
        this.scenarios = new EvaluationScenarioFactory()::create;
        this.editedMaps = initializer::setupNewGame;
    }

    LocalGameSessionFactory(GameSaveService saves, Supplier<GameState> newGame,
                            Function<EvaluationScenario, GameState> scenarios) {
        this.saves = Objects.requireNonNull(saves, "saves");
        this.newGame = Objects.requireNonNull(newGame, "newGame");
        this.scenarios = Objects.requireNonNull(scenarios, "scenarios");
        this.editedMaps = new GameInitializer()::setupNewGame;
    }

    public LocalGameSession newGame() {
        return resume(newGame.get());
    }

    public LocalGameSession newScenario(EvaluationScenario scenario) {
        return resume(scenarios.apply(Objects.requireNonNull(scenario, "scenario")));
    }

    public LocalGameSession newEditedMapGame(MapDesign design) {
        return resume(editedMaps.apply(Objects.requireNonNull(design, "design")));
    }

    public LocalGameSession resume(GameState state) {
        return new LocalGameSession(Objects.requireNonNull(state, "state"), saves);
    }
}
