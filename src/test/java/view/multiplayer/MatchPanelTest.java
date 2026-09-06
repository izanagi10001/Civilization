package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchStateParser;
import client.network.SendReceipt;
import client.network.SendStatus;
import client.state.ClientState;
import org.junit.jupiter.api.Test;
import protocol.message.MessageId;
import server.game.AuthoritativeMatchState;
import server.game.MatchTestAccess;
import server.visibility.MatchStateProjector;

import javax.swing.SwingUtilities;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchPanelTest {
    @Test
    void endTurnControlMirrorsTheServerOwnedActivePlayerState() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        var activeView = parse(match, match.players().get(0).playerId());
        var waitingView = parse(match, match.players().get(1).playerId());
        AtomicReference<MatchPanel> reference = new AtomicReference<>();

        SwingUtilities.invokeAndWait(() -> {
            MatchPanel panel = new MatchPanel(new NoOpActions());
            panel.render(activeView);
            assertTrue(panel.isEndTurnEnabled());
            assertEquals(1, panel.displayedRevision());
            panel.render(waitingView);
            assertFalse(panel.isEndTurnEnabled());
            reference.set(panel);
        });

        assertFalse(reference.get().isEndTurnEnabled());
    }

    private static client.match.MatchViewState parse(
            AuthoritativeMatchState match,
            model.entity.OwnerId viewer
    ) {
        return new MatchStateParser().parse(ClientState.from(new MatchStateProjector().project(
                match, viewer, match.revision(), "MATCH_STARTED")));
    }

    private static final class NoOpActions implements MatchUiActions {
        @Override
        public SendReceipt moveUnit(String unitId, int row, int column) {
            return accepted();
        }

        @Override
        public SendReceipt endTurn() {
            return accepted();
        }

        @Override
        public SendReceipt refreshState() {
            return accepted();
        }

        private static SendReceipt accepted() {
            return new SendReceipt(MessageId.create(), SendStatus.QUEUED, 1, "");
        }
    }
}
