package model.production;

import model.game.GameState;
import model.technology.TechnologyManager;
import model.technology.TechnologyType;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

public final class ResearchTechnologyCommand extends AbstractProductionCommand {
    @Serial
    private static final long serialVersionUID = 1L;

    private final TechnologyType technologyType;

    public ResearchTechnologyCommand(TechnologyType technologyType) {
        super(Objects.requireNonNull(technologyType, "technologyType").getDisplayName(),
                technologyType.getRequiredTurns(), technologyType.getCost());
        this.technologyType = technologyType;
    }

    @Override
    public ProductionCommandType getType() {
        return ProductionCommandType.TECHNOLOGY;
    }

    @Override
    protected Optional<String> validateCommand(GameState state) {
        TechnologyManager manager = state.getPlayerTownHall().getTechnologyManager();
        if (manager.isUnlocked(technologyType)) return Optional.of("Technology is already researched");
        if (!state.getPlayerTownHall().getLevel().meets(technologyType.getRequiredTownHallLevel())) {
            return Optional.of(technologyType.getRequiredTownHallLevel().getDisplayName() + " is required");
        }
        if (!manager.hasPrerequisitesFor(technologyType)) {
            return Optional.of("Required technologies are missing");
        }
        return Optional.empty();
    }

    @Override
    protected boolean completeCommand(GameState state) {
        state.getPlayerTownHall().getTechnologyManager().unlockTechnology(technologyType);
        technologyType.applyCompletionEffect(state);
        return true;
    }

    public TechnologyType getTechnologyType() {
        return technologyType;
    }
}
