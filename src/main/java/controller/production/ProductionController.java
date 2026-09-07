package controller.production;

import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.game.GameState;
import model.production.ProductionCommand;
import model.production.ProductionCommandFactory;
import model.production.ProductionCommandType;
import model.technology.TechnologyType;
import model.units.UnitType;

import java.util.Objects;

public final class ProductionController {
    private final GameState state;
    private final ProductionCommandFactory commandFactory;

    public ProductionController(GameState state) {
        this(state, new ProductionCommandFactory());
    }

    public ProductionController(GameState state, ProductionCommandFactory commandFactory) {
        this.state = Objects.requireNonNull(state, "state");
        this.commandFactory = Objects.requireNonNull(commandFactory, "commandFactory");
    }

    public boolean queueUnit(UnitType unitType) {
        return unitType != null && submit(commandFactory.createUnitCommand(unitType));
    }

    public boolean queueTechnology(TechnologyType technologyType) {
        return technologyType != null && submit(commandFactory.createTechnologyCommand(technologyType));
    }

    public boolean queueTownHallUpgrade(TownHallLevel targetLevel) {
        return targetLevel != null && submit(commandFactory.createUpgradeCommand(targetLevel));
    }

    public boolean cancelActiveCommand() {
        return townHall().getProductionQueue().cancelActiveCommand();
    }

    public boolean cancelActiveCommand(ProductionCommandType type) {
        return townHall().getProductionQueue().cancelActiveCommand(type);
    }

    public ProductionAvailability getUnitAvailability(UnitType unitType) {
        if (unitType == null) return ProductionAvailability.denied("Unknown unit type");
        return availability(commandFactory.createUnitCommand(unitType));
    }

    public ProductionAvailability getTechnologyAvailability(TechnologyType technologyType) {
        if (technologyType == null) return ProductionAvailability.denied("Unknown technology");
        return availability(commandFactory.createTechnologyCommand(technologyType));
    }

    public ProductionAvailability getUpgradeAvailability(TownHallLevel targetLevel) {
        if (targetLevel == null || targetLevel == TownHallLevel.BASE_CAMP) {
            return ProductionAvailability.denied("No Town Hall upgrade is available");
        }
        return availability(commandFactory.createUpgradeCommand(targetLevel));
    }

    private boolean submit(ProductionCommand command) {
        return townHall().getProductionQueue().submit(command, state);
    }

    private ProductionAvailability availability(ProductionCommand command) {
        if (!townHall().getProductionQueue().canAcceptCommand(command.getType())) {
            String lane = command.getType() == ProductionCommandType.TECHNOLOGY
                    ? "Research is already in progress"
                    : "Town production is already in progress";
            return ProductionAvailability.denied(lane);
        }
        return command.getStartFailure(state)
                .map(ProductionAvailability::denied)
                .orElseGet(ProductionAvailability::allowed);
    }

    private TownHall townHall() {
        return state.getPlayerTownHall();
    }
}
