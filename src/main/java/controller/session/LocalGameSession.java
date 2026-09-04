package controller.session;

import controller.TurnController;
import controller.combat.CombatController;
import controller.infrastructure.InfrastructureController;
import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.production.NavalProductionController;
import controller.trade.TradeController;
import controller.tribe.TribeController;
import controller.turn.TurnEventBus;
import controller.turn.TurnEventBusFactory;
import controller.turn.TurnPhase;
import controller.turn.system.AutosaveSystem;
import controller.unit.BorderExpanderController;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.game.GameState;
import util.save.GameSaveService;

import java.util.Objects;

public final class LocalGameSession {
    private final GameState state;
    private final TurnController turns;
    private final MovementController movement;
    private final BuilderController building;
    private final WorkerController workers;
    private final BorderExpanderController borders;
    private final CombatController combat;
    private final TribeController tribes;
    private final InfrastructureController infrastructure;
    private final ProductionController production;
    private final TradeController trade;
    private final NavalProductionController navalProduction;

    LocalGameSession(GameState state, GameSaveService saves) {
        this.state = Objects.requireNonNull(state, "state");
        Objects.requireNonNull(saves, "saves");
        TurnEventBus events = TurnEventBusFactory.createDefault();
        events.subscribe(TurnPhase.AUTOSAVE, new AutosaveSystem(saves));
        turns = new TurnController(state, events);
        movement = new MovementController(state);
        building = new BuilderController(state);
        workers = new WorkerController();
        borders = new BorderExpanderController(state);
        combat = new CombatController(state);
        tribes = new TribeController(state);
        infrastructure = new InfrastructureController(state);
        production = new ProductionController(state);
        trade = new TradeController(state);
        navalProduction = new NavalProductionController(state);
    }

    public GameState state() { return state; }
    public TurnController turns() { return turns; }
    public MovementController movement() { return movement; }
    public BuilderController building() { return building; }
    public WorkerController workers() { return workers; }
    public BorderExpanderController borders() { return borders; }
    public CombatController combat() { return combat; }
    public TribeController tribes() { return tribes; }
    public InfrastructureController infrastructure() { return infrastructure; }
    public ProductionController production() { return production; }
    public TradeController trade() { return trade; }
    public NavalProductionController navalProduction() { return navalProduction; }
}
