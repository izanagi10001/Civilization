package model.production;

import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.game.GameState;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

public final class UpgradeTownHallCommand extends AbstractProductionCommand {
    @Serial
    private static final long serialVersionUID = 1L;

    private final TownHallLevel targetLevel;

    public UpgradeTownHallCommand(TownHallLevel targetLevel) {
        super("Upgrade to " + Objects.requireNonNull(targetLevel, "targetLevel").getDisplayName(),
                targetLevel.getRequiredTurns(), targetLevel.getUpgradeCost());
        if (targetLevel == TownHallLevel.BASE_CAMP) throw new IllegalArgumentException("targetLevel");
        this.targetLevel = targetLevel;
    }

    @Override
    public ProductionCommandType getType() {
        return ProductionCommandType.TOWN_HALL_UPGRADE;
    }

    @Override
    protected Optional<String> validateCommand(GameState state) {
        TownHall townHall = state.getPlayerTownHall();
        if (!townHall.isActive()) return Optional.of("Town Hall is inactive");
        if (townHall.getLevel().next().filter(targetLevel::equals).isEmpty()) {
            return Optional.of("Town Hall upgrades must be completed in order");
        }
        return Optional.empty();
    }

    @Override
    protected boolean completeCommand(GameState state) {
        return state.getPlayerTownHall().upgradeTo(targetLevel);
    }

    public TownHallLevel getTargetLevel() {
        return targetLevel;
    }
}
