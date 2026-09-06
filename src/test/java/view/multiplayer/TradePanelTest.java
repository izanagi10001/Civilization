package view.multiplayer;

import client.controller.MatchUiActions;
import client.match.MatchStateParser;
import client.match.MatchViewState;
import client.network.SendReceipt;
import client.network.SendStatus;
import client.state.ClientState;
import model.entity.OwnerId;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import protocol.message.MessageId;
import server.game.AuthoritativeMatchState;
import server.game.MatchTestAccess;
import server.trade.PlayerTradeOffer;
import server.trade.TradeOfferId;
import server.visibility.MatchStateProjector;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePanelTest {
    @Test
    void createAndInboxControlsFollowTermsRolesAndActiveTurn() throws Exception {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        OwnerId host = match.players().get(0).playerId();
        OwnerId guest = match.players().get(1).playerId();
        RecordingActions actions = new RecordingActions();

        SwingUtilities.invokeAndWait(() -> {
            TradePanel panel = new TradePanel(actions, receipt -> { });
            panel.render(view(match, host));
            panel.selectTarget(guest.toString());
            assertFalse(panel.isCreateOfferEnabled());
            panel.setTradeAmount(true, "WOOD", 10);
            panel.setTradeAmount(false, "FOOD", 5);
            assertTrue(panel.isCreateOfferEnabled());
            panel.clickCreateOffer();
            assertEquals("create:" + guest + ":{WOOD=10}:{FOOD=5}", actions.lastAction.get());
        });

        PlayerTradeOffer offer = new PlayerTradeOffer(
                new TradeOfferId(UUID.nameUUIDFromBytes("ui-trade".getBytes())),
                Instant.parse("2026-09-06T13:20:00Z"), host, guest,
                Map.of(ResourceType.WOOD, 10), Map.of(ResourceType.FOOD, 5));
        match.createTradeOffer(offer);
        match.advanceRevision();

        SwingUtilities.invokeAndWait(() -> {
            TradePanel waiting = new TradePanel(actions, receipt -> { });
            waiting.render(view(match, guest));
            assertFalse(waiting.isAcceptEnabled());
            assertFalse(waiting.isRejectEnabled());
        });

        match.endTurn(host);

        SwingUtilities.invokeAndWait(() -> {
            TradePanel active = new TradePanel(actions, receipt -> { });
            active.render(view(match, guest));
            active.selectInboxOffer(offer.id().toString());
            assertTrue(active.isAcceptEnabled());
            assertTrue(active.isRejectEnabled());
            assertFalse(active.isCancelEnabled());
            active.clickAccept();
            assertEquals("accept:" + offer.id(), actions.lastAction.get());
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
        public SendReceipt createTradeOffer(
                String targetPlayerId,
                Map<String, Integer> offeredResources,
                Map<String, Integer> requestedResources
        ) {
            lastAction.set("create:" + targetPlayerId + ':' + offeredResources + ':' + requestedResources);
            return accepted();
        }

        @Override
        public SendReceipt acceptTradeOffer(String tradeOfferId) {
            lastAction.set("accept:" + tradeOfferId);
            return accepted();
        }

        private static SendReceipt accepted() {
            return new SendReceipt(MessageId.create(), SendStatus.QUEUED, 1, "");
        }
    }
}
