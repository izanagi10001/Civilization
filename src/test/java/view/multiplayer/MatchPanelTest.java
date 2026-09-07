package view.multiplayer;

import client.combat.BattleReportView;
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
import java.time.Instant;
import java.util.List;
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

    @Test
    void defenderBattleReportRemainsQueuedUntilTheirTurnStarts() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        var host = match.players().get(0).playerId();
        var guest = match.players().get(1).playerId();
        var waitingView = parse(match, guest);
        BattleReportView report = new BattleReportView(
                "battle", Instant.parse("2026-09-06T12:00:00Z"), 1, "Host", "Guest",
                "UNIT_STACK", List.of("SWORDSMAN:6=6"), List.of("ARCHER:2=2"),
                List.of("6 vs 2 -> ATTACKER"), 0, 1, 0, List.of("unit"), false,
                "Host attacked the defending army.");

        SwingUtilities.invokeAndWait(() -> {
            MatchPanel panel = new MatchPanel(new NoOpActions());
            panel.render(waitingView);
            panel.showBattleReport(report);
            panel.showBattleReport(new BattleReportView(
                    "battle-2", report.createdAt(), report.round(), "Host", "Guest",
                    "BUILDING", List.of(), List.of(), List.of(), 0, 0, 20,
                    List.of(), false, "A second attack damaged the farm."));
            assertEquals("", panel.displayedBattleReport());
            match.endTurn(host);
            panel.render(parse(match, guest));
            assertTrue(panel.displayedBattleReport().contains("Host attacked"));
            assertTrue(panel.displayedBattleReport().contains("6 vs 2"));
            assertTrue(panel.displayedBattleReport().contains("second attack"));
        });
    }

    @Test
    void finalBattleReportIsShownWhenDefenderIsEliminatedBeforeTheirNextTurn() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.threePlayerMatch();
        var defender = match.players().get(1);
        BattleReportView report = new BattleReportView(
                "final-battle", Instant.parse("2026-09-06T12:00:00Z"), 1, "Host", "Defender",
                "BUILDING", List.of(), List.of(), List.of(), 0, 0, 200,
                List.of(), true, "The final Town Hall was destroyed.");

        SwingUtilities.invokeAndWait(() -> {
            MatchPanel panel = new MatchPanel(new NoOpActions());
            panel.render(parse(match, defender.playerId()));
            panel.showBattleReport(report);
            assertEquals("", panel.displayedBattleReport());
            defender.gameState().getPlayerTownHall().destroy();
            match.resolveDefeatedPlayers();
            panel.render(parse(match, defender.playerId()));
            assertTrue(panel.displayedBattleReport().contains("final Town Hall"));
            assertFalse(panel.isEndTurnEnabled());
        });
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
