package client.match;

import client.state.ClientState;
import org.junit.jupiter.api.Test;
import protocol.message.StateUpdateBroadcast;
import server.game.AuthoritativeMatchState;
import server.game.MatchTestAccess;
import server.visibility.MatchStateProjector;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;
import server.trade.PlayerTradeOffer;
import server.trade.TradeOfferId;
import model.resources.ResourceType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchStateParserTest {
    @Test
    void parserCreatesAnImmutableUiModelFromAFilteredProtocolSnapshot() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        StateUpdateBroadcast projection = new MatchStateProjector().project(
                match, match.activePlayerId(), match.revision(), "MATCH_STARTED");

        MatchViewState view = new MatchStateParser().parse(ClientState.from(projection));

        assertEquals(match.id().toString(), view.matchId());
        assertEquals(match.gameMap().getWidth(), view.mapWidth());
        assertTrue(view.localTurn());
        assertEquals(5, view.units().stream().filter(unit -> unit.ownedBy(view.localPlayerId())).count());
        assertEquals(50, view.resources().get("FOOD"));
        assertThrows(UnsupportedOperationException.class, () -> view.resources().put("FOOD", 999));
    }

    @Test
    void parserRejectsIncompleteOrMalformedServerState() {
        MatchStateParser parser = new MatchStateParser();

        assertThrows(IllegalArgumentException.class,
                () -> parser.parse(new ClientState(1, "MATCH_STARTED", Map.of())));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(new ClientState(
                1, "MATCH_STARTED", Map.of(
                "match.id", "id",
                "match.createdAt", "not-an-instant"
        ))));
    }

    @Test
    void parserIncludesPrivateAllianceInboxWithoutDomainObjects() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        var requester = match.players().get(0).playerId();
        var recipient = match.players().get(1).playerId();
        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes("parser-alliance".getBytes())),
                Instant.parse("2026-09-06T12:10:00Z"), requester, recipient);
        match.requestAlliance(request);
        match.advanceRevision();
        StateUpdateBroadcast projection = new MatchStateProjector().project(
                match, recipient, match.revision(), "ALLIANCE_REQUESTED");

        MatchViewState view = new MatchStateParser().parse(ClientState.from(projection));

        assertEquals(1, view.allianceRequests().size());
        RemoteAllianceRequest remote = view.allianceRequests().get(0);
        assertEquals(request.id().toString(), remote.id());
        assertTrue(remote.incomingFor(view.localPlayerId()));
        assertThrows(UnsupportedOperationException.class,
                () -> view.allianceRequests().add(remote));
    }

    @Test
    void parserIncludesImmutableTradeInboxAndReservedBalances() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        var requester = match.players().get(0).playerId();
        var recipient = match.players().get(1).playerId();
        PlayerTradeOffer offer = new PlayerTradeOffer(
                new TradeOfferId(UUID.nameUUIDFromBytes("parser-trade".getBytes())),
                Instant.parse("2026-09-06T13:15:00Z"), requester, recipient,
                Map.of(ResourceType.WOOD, 8), Map.of(ResourceType.STONE, 3));
        match.createTradeOffer(offer);
        match.advanceRevision();

        MatchViewState view = new MatchStateParser().parse(ClientState.from(
                new MatchStateProjector().project(
                        match, requester, match.revision(), "TRADE_OFFER_CREATED")));

        assertEquals(42, view.resources().get("WOOD"));
        assertEquals(8, view.reservedResources().get("WOOD"));
        assertEquals(1, view.tradeOffers().size());
        assertEquals(Map.of("WOOD", 8), view.tradeOffers().get(0).offeredResources());
        assertEquals(Map.of("STONE", 3), view.tradeOffers().get(0).requestedResources());
        assertThrows(UnsupportedOperationException.class,
                () -> view.tradeOffers().add(view.tradeOffers().get(0)));
    }
}
