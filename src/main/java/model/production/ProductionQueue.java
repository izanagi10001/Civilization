package model.production;

import model.game.GameState;

import java.io.Serial;
import java.io.Serializable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ProductionQueue implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private ProductionCommand activeCommand;
    private ProductionCommand activeResearchCommand;

    public boolean submit(ProductionCommand command, GameState state) {
        Objects.requireNonNull(state, "state");
        if (command == null || !canAcceptCommand(command.getType()) || !command.start(state)) return false;
        if (command.getType() == ProductionCommandType.TECHNOLOGY) activeResearchCommand = command;
        else activeCommand = command;
        return true;
    }

    public void progressTurn(GameState state) {
        activeCommand = progress(activeCommand, state);
        activeResearchCommand = progress(activeResearchCommand, state);
    }

    public boolean cancelActiveCommand() {
        return activeCommand != null
                ? cancelActiveCommand(activeCommand.getType())
                : cancelActiveCommand(ProductionCommandType.TECHNOLOGY);
    }

    public boolean cancelActiveCommand(ProductionCommandType type) {
        if (type == null) return false;
        if (type == ProductionCommandType.TECHNOLOGY) {
            if (activeResearchCommand == null || !activeResearchCommand.cancel()) return false;
            activeResearchCommand = null;
            return true;
        }
        if (activeCommand == null || !activeCommand.cancel()) return false;
        activeCommand = null;
        return true;
    }

    public Optional<ProductionCommand> getActiveCommand() {
        return Optional.ofNullable(activeCommand != null ? activeCommand : activeResearchCommand);
    }

    public Optional<ProductionCommand> getActiveProductionCommand() {
        return Optional.ofNullable(activeCommand);
    }

    public Optional<ProductionCommand> getActiveResearchCommand() {
        return Optional.ofNullable(activeResearchCommand);
    }

    public List<ProductionCommand> getActiveCommands() {
        if (activeCommand == null && activeResearchCommand == null) return List.of();
        if (activeCommand == null) return List.of(activeResearchCommand);
        if (activeResearchCommand == null) return List.of(activeCommand);
        return List.of(activeCommand, activeResearchCommand);
    }

    public boolean canAcceptCommand() {
        return activeCommand == null && activeResearchCommand == null;
    }

    public boolean canAcceptCommand(ProductionCommandType type) {
        if (type == null) return false;
        return type == ProductionCommandType.TECHNOLOGY
                ? activeResearchCommand == null
                : activeCommand == null;
    }

    private ProductionCommand progress(ProductionCommand command, GameState state) {
        if (command == null) return null;
        command.progress(state);
        return command.getStatus() == ProductionCommandStatus.COMPLETED ? null : command;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (activeCommand != null && activeCommand.getType() == ProductionCommandType.TECHNOLOGY) {
            if (activeResearchCommand == null) activeResearchCommand = activeCommand;
            activeCommand = null;
        }
    }
}
