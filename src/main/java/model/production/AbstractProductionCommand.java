package model.production;

import model.game.GameState;
import model.resources.ResourceType;

import java.io.Serial;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public abstract class AbstractProductionCommand implements ProductionCommand {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String name;
    private final int totalTurns;
    private final Map<ResourceType, Integer> cost;
    private int turnsRemaining;
    private ProductionCommandStatus status;

    protected AbstractProductionCommand(String name, int totalTurns, Map<ResourceType, Integer> cost) {
        if (totalTurns <= 0) throw new IllegalArgumentException("totalTurns");
        this.name = Objects.requireNonNull(name, "name");
        this.cost = Map.copyOf(Objects.requireNonNull(cost, "cost"));
        if (this.cost.entrySet().stream().anyMatch(entry -> entry.getKey() == null
                || entry.getValue() == null || entry.getValue() < 0)) {
            throw new IllegalArgumentException("cost");
        }
        this.totalTurns = totalTurns;
        turnsRemaining = totalTurns;
        status = ProductionCommandStatus.CREATED;
    }

    @Override
    public final Optional<String> getStartFailure(GameState state) {
        Objects.requireNonNull(state, "state");
        if (status != ProductionCommandStatus.CREATED) {
            return Optional.of("This command has already been started");
        }
        Optional<String> commandFailure = validateCommand(state);
        if (commandFailure.isPresent()) return commandFailure;
        if (!state.getPlayerTownHall().getTreasury().canAfford(cost)) {
            String missing = cost.entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .filter(entry -> state.getPlayerTownHall().getTreasury().getAmount(entry.getKey()) < entry.getValue())
                    .map(entry -> entry.getKey() + " "
                            + state.getPlayerTownHall().getTreasury().getAmount(entry.getKey()) + "/" + entry.getValue())
                    .collect(Collectors.joining(", "));
            return Optional.of("Not enough resources: " + missing);
        }
        return Optional.empty();
    }

    @Override
    public final boolean start(GameState state) {
        if (getStartFailure(state).isPresent()) return false;
        if (!state.getPlayerTownHall().getTreasury().spend(cost)) return false;
        status = ProductionCommandStatus.ACTIVE;
        return true;
    }

    @Override
    public final void progress(GameState state) {
        Objects.requireNonNull(state, "state");
        if (status != ProductionCommandStatus.ACTIVE) return;
        if (turnsRemaining > 0) turnsRemaining--;
        if (turnsRemaining == 0 && completeCommand(state)) {
            status = ProductionCommandStatus.COMPLETED;
        }
    }

    @Override
    public final boolean cancel() {
        if (status != ProductionCommandStatus.ACTIVE) return false;
        status = ProductionCommandStatus.CANCELLED;
        return true;
    }

    protected abstract Optional<String> validateCommand(GameState state);

    protected abstract boolean completeCommand(GameState state);

    @Override
    public final String getName() {
        return name;
    }

    @Override
    public final int getTotalTurns() {
        return totalTurns;
    }

    @Override
    public final int getTurnsRemaining() {
        return turnsRemaining;
    }

    @Override
    public final Map<ResourceType, Integer> getCost() {
        return cost;
    }

    @Override
    public final ProductionCommandStatus getStatus() {
        return status;
    }
}
