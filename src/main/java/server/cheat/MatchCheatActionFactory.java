package server.cheat;

import server.action.ActionMutationResult;
import server.action.ServerActionDefinition;
import server.game.AuthoritativeMatchState;
import server.game.MatchActions;
import server.game.MatchStateBroadcaster;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MatchCheatActionFactory {
    private final MatchStateBroadcaster broadcaster;
    private final ServerCheatService service = new ServerCheatService();

    public MatchCheatActionFactory(MatchStateBroadcaster broadcaster) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
    }

    public List<ServerActionDefinition<AuthoritativeMatchState>> definitions() {
        return List.of(new ServerActionDefinition<>(MatchActions.CHEAT_COMMAND,
                List.of((state, action) -> service.failure(state, action.playerId(),
                        action.argument("command").orElse(""))),
                (state, action) -> {
                    String cheat = service.execute(state, action.playerId(),
                            action.argument("command").orElseThrow());
                    state.advanceRevision();
                    return ActionMutationResult.changed("CHEAT_APPLIED", Map.of("command", cheat),
                            broadcaster.afterAction(state, "CHEAT_APPLIED", action.message()));
                }));
    }
}
