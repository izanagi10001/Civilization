package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchStateParser;
import client.match.MatchViewState;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiplomacyPanelTest {
    @Test
    void controlsFollowTurnRelationAndPendingRequestState() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        OwnerId host = match.players().get(0).playerId();
        OwnerId guest = match.players().get(1).playerId();
        RecordingActions actions = new RecordingActions();

        SwingUtilities.invokeAndWait(() -> {
            DiplomacyPanel panel = new DiplomacyPanel(actions, receipt -> { });
            panel.render(view(match, host));
            panel.selectTarget(guest.toString());
            assertTrue(panel.isRequestAllianceEnabled());
            assertTrue(panel.isDeclareWarEnabled());
            assertFalse(panel.isBreakAllianceEnabled());
            panel.clickRequestAlliance();
            assertEquals("request:" + guest, actions.lastAction.get());
        });

        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes("ui-alliance".getBytes())),
                Instant.parse("2026-09-06T12:15:00Z"), host, guest);
        match.requestAlliance(request);
        match.advanceRevision();

        SwingUtilities.invokeAndWait(() -> {
            DiplomacyPanel waiting = new DiplomacyPanel(actions, receipt -> { });
            waiting.render(view(match, guest));
            assertFalse(waiting.isAcceptAllianceEnabled());
            assertFalse(waiting.isRejectAllianceEnabled());
        });

        match.endTurn(host);

        SwingUtilities.invokeAndWait(() -> {
            DiplomacyPanel active = new DiplomacyPanel(actions, receipt -> { });
            active.render(view(match, guest));
            active.selectIncomingRequest(request.id().toString());
            assertTrue(active.isAcceptAllianceEnabled());
            assertTrue(active.isRejectAllianceEnabled());
            active.clickAcceptAlliance();
            assertEquals("accept:" + request.id(), actions.lastAction.get());
        });
    }

    private static MatchViewState view(AuthoritativeMatchState match, OwnerId viewer) {
        return new MatchStateParser().parse(ClientState.from(new MatchStateProjector().project(
                match, viewer, match.revision(), "STATE_REFRESHED")));
    }

    private static final class RecordingActions implements MatchUiActions {
        private final AtomicReference<String> lastAction = new AtomicReference<>();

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

        @Override
        public SendReceipt requestAlliance(String targetPlayerId) {
            lastAction.set("request:" + targetPlayerId);
            return accepted();
        }

        @Override
        public SendReceipt acceptAlliance(String allianceRequestId) {
            lastAction.set("accept:" + allianceRequestId);
            return accepted();
        }

        private static SendReceipt accepted() {
            return new SendReceipt(MessageId.create(), SendStatus.QUEUED, 1, "");
        }
    }
}
