package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchStateParser;
import client.network.SendReceipt;
import client.network.SendStatus;
import client.state.ClientState;
import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.message.MessageId;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;
import server.game.AuthoritativeMatchState;
import server.game.MatchTestAccess;
import server.visibility.MatchStateProjector;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemoteMapCanvasTest {
    @Test
    void territoryBordersUseTheCurrentDiplomaticRelationColors() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        OwnerId viewer = match.players().get(0).playerId();
        OwnerId other = match.players().get(1).playerId();
        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes("border-alliance".getBytes())),
                Instant.parse("2026-09-06T12:25:00Z"), viewer, other);
        match.requestAlliance(request);
        assertTrue(match.acceptAlliance(request.id(), other));
        match.advanceRevision();

        SwingUtilities.invokeAndWait(() -> {
            RemoteMapCanvas canvas = new RemoteMapCanvas(new NoOpActions(), (message, error) -> { });
            canvas.render(view(match, viewer));
            assertEquals(MultiplayerTheme.GOLD, canvas.territoryBorderColor(viewer.toString()));
            assertEquals(MultiplayerTheme.SUCCESS, canvas.territoryBorderColor(other.toString()));

            assertTrue(match.declareWar(viewer, other));
            match.advanceRevision();
            canvas.render(view(match, viewer));
            assertEquals(MultiplayerTheme.DANGER, canvas.territoryBorderColor(other.toString()));
        });
    }

    private static client.match.MatchViewState view(
            AuthoritativeMatchState match,
            OwnerId viewer
    ) {
        return new MatchStateParser().parse(ClientState.from(new MatchStateProjector().project(
                match, viewer, match.revision(), "STATE_REFRESHED")));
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
