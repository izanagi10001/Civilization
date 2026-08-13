package model.production;

import model.game.GameState;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;

public final class ProductionQueue implements Serializable {
    @Serial
    private static final long serialVersionUID = 2L;

    private ProductionCommand activeCommand;

    public boolean submit(ProductionCommand command, GameState state) {
        Objects.requireNonNull(state, "state");
        if (activeCommand != null || command == null || !command.start(state)) return false;
        activeCommand = command;
        return true;
    }

    public void progressTurn(GameState state) {
        if (activeCommand == null) return;
        activeCommand.progress(state);
        if (activeCommand.getStatus() == ProductionCommandStatus.COMPLETED) activeCommand = null;
    }

    public boolean cancelActiveCommand() {
        if (activeCommand == null || !activeCommand.cancel()) return false;
        activeCommand = null;
        return true;
    }

    public Optional<ProductionCommand> getActiveCommand() {
        return Optional.ofNullable(activeCommand);
    }

    public boolean canAcceptCommand() {
        return activeCommand == null;
    }
}
