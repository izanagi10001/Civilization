package server.visibility;

import model.buildings.TownHall;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import protocol.message.StateUpdateBroadcast;
import protocol.state.MatchStateFields;
import server.game.AuthoritativeMatchState;
import server.game.MatchPlayer;
import server.game.MatchTestAccess;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;
import server.trade.PlayerTradeOffer;
import server.trade.TradeOfferId;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchStateProjectorTest {
    @Test
    void projectionIncludesOwnStateButNeverLeaksHiddenEnemyEntitiesOrHexes() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer viewer = match.players().get(0);
        MatchPlayer enemy = match.players().get(1);
        OwnerId viewerId = viewer.playerId();
        StateUpdateBroadcast update = new MatchStateProjector().project(
                match, viewerId, match.revision(), "MATCH_STARTED");
        Map<String, String> state = update.visibleState();
        TownHall hiddenTownHall = enemy.gameState().getPlayerTownHall();
        MapPosition hiddenPosition = new MapPosition(hiddenTownHall.getCurrentHex().getRow(),
                hiddenTownHall.getCurrentHex().getCol());

        assertEquals(viewerId.toString(), state.get(MatchStateFields.LOCAL_PLAYER_ID));
        assertEquals("true", state.get(MatchStateFields.LOCAL_TURN));
        assertTrue(indexedValues(state, "units", "ownerId").contains(viewerId.toString()));
        assertFalse(indexedValues(state, "units", "ownerId").contains(enemy.playerId().toString()));
        assertFalse(indexedValues(state, "buildings", "ownerId").contains(enemy.playerId().toString()));
        assertFalse(containsHex(state, hiddenPosition));
    }

    @Test
    void enemyActionPointsAreNeverProjectedEvenWhenEnemyUnitIsVisible() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer viewer = match.players().get(0);
        MatchPlayer enemy = match.players().get(1);
        var enemyUnit = enemy.gameState().getPlayerUnits().get(0);
        var visibleHex = viewer.gameState().getPlayerTownHall().getCurrentHex();
        assertTrue(enemyUnit.relocateByHazard(visibleHex));
        match.refreshExploration();

        Map<String, String> state = new MatchStateProjector().project(
                match, viewer.playerId(), match.revision(), "MATCH_STARTED").visibleState();
        int enemyIndex = findIndex(state, MatchStateFields.UNIT_COUNT, "units", "id", enemyUnit.getId().toString());

        assertTrue(enemyIndex >= 0);
        assertFalse(state.containsKey(MatchStateFields.unit(enemyIndex, "actionPoints")));
        assertTrue(state.containsKey(MatchStateFields.unit(enemyIndex, "hitPoints")));
    }

    @Test
    void pendingAllianceRequestIsProjectedOnlyToItsTwoParticipants() {
        AuthoritativeMatchState match = MatchTestAccess.threePlayerMatch();
        OwnerId requester = match.players().get(0).playerId();
        OwnerId recipient = match.players().get(1).playerId();
        OwnerId outsider = match.players().get(2).playerId();
        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes("private-alliance".getBytes())),
                Instant.parse("2026-09-06T12:05:00Z"), requester, recipient);
        match.requestAlliance(request);
        match.advanceRevision();
        MatchStateProjector projector = new MatchStateProjector();

        Map<String, String> requesterState = projector.project(
                match, requester, match.revision(), "ALLIANCE_REQUESTED").visibleState();
        Map<String, String> recipientState = projector.project(
                match, recipient, match.revision(), "ALLIANCE_REQUESTED").visibleState();
        Map<String, String> outsiderState = projector.project(
                match, outsider, match.revision(), "STATE_REFRESHED").visibleState();

        assertEquals("1", requesterState.get(MatchStateFields.ALLIANCE_REQUEST_COUNT));
        assertEquals(request.id().toString(),
                recipientState.get(MatchStateFields.allianceRequest(0, "id")));
        assertEquals("0", outsiderState.get(MatchStateFields.ALLIANCE_REQUEST_COUNT));
        assertFalse(outsiderState.keySet().stream()
                .anyMatch(key -> key.startsWith("diplomacy.allianceRequests.0.")));
    }

    @Test
    void allianceSharesCurrentMapVisionButNotPrivateActionPointsAndBreakRevokesIt() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer viewer = match.players().get(0);
        MatchPlayer ally = match.players().get(1);
        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes("shared-vision".getBytes())),
                Instant.parse("2026-09-06T12:20:00Z"), viewer.playerId(), ally.playerId());
        match.requestAlliance(request);
        assertTrue(match.acceptAlliance(request.id(), ally.playerId()));
        match.advanceRevision();
        MatchStateProjector projector = new MatchStateProjector();

        Map<String, String> alliedState = projector.project(
                match, viewer.playerId(), match.revision(), "ALLIANCE_ACCEPTED").visibleState();
        var allyUnit = ally.gameState().getPlayerUnits().get(0);
        var allyTownHall = ally.gameState().getPlayerTownHall();
        int allyUnitIndex = findIndex(alliedState, MatchStateFields.UNIT_COUNT,
                "units", "id", allyUnit.getId().toString());
        int allyBuildingIndex = findIndex(alliedState, MatchStateFields.BUILDING_COUNT,
                "buildings", "id", allyTownHall.getId().toString());

        assertTrue(allyUnitIndex >= 0);
        assertTrue(allyBuildingIndex >= 0);
        assertFalse(alliedState.containsKey(MatchStateFields.unit(allyUnitIndex, "actionPoints")));
        assertEquals("ALLIED", indexedPlayerRelation(alliedState, ally.playerId()));

        assertTrue(match.breakAlliance(viewer.playerId(), ally.playerId()));
        match.advanceRevision();
        Map<String, String> separatedState = projector.project(
                match, viewer.playerId(), match.revision(), "ALLIANCE_BROKEN").visibleState();
        MapPosition formerCapital = new MapPosition(
                allyTownHall.getCurrentHex().getRow(), allyTownHall.getCurrentHex().getCol());
        int capitalIndex = findHexIndex(separatedState, formerCapital);

        assertEquals(-1, findIndex(separatedState, MatchStateFields.BUILDING_COUNT,
                "buildings", "id", allyTownHall.getId().toString()));
        assertTrue(capitalIndex >= 0);
        assertEquals("EXPLORED", separatedState.get(MatchStateFields.hex(capitalIndex, "visibility")));
    }

    @Test
    void tradeInboxAndReservationsAreProjectedOnlyToTheirOwnersAndRecipient() {
        AuthoritativeMatchState match = MatchTestAccess.threePlayerMatch();
        OwnerId requester = match.players().get(0).playerId();
        OwnerId recipient = match.players().get(1).playerId();
        OwnerId outsider = match.players().get(2).playerId();
        PlayerTradeOffer offer = new PlayerTradeOffer(
                new TradeOfferId(UUID.nameUUIDFromBytes("private-trade".getBytes())),
                Instant.parse("2026-09-06T13:10:00Z"), requester, recipient,
                Map.of(ResourceType.WOOD, 10), Map.of(ResourceType.FOOD, 5));
        match.createTradeOffer(offer);
        match.advanceRevision();
        MatchStateProjector projector = new MatchStateProjector();

        Map<String, String> requesterState = projector.project(
                match, requester, match.revision(), "TRADE_OFFER_CREATED").visibleState();
        Map<String, String> recipientState = projector.project(
                match, recipient, match.revision(), "TRADE_OFFER_CREATED").visibleState();
        Map<String, String> outsiderState = projector.project(
                match, outsider, match.revision(), "STATE_REFRESHED").visibleState();

        assertEquals("1", requesterState.get(MatchStateFields.TRADE_OFFER_COUNT));
        assertEquals("40", requesterState.get(MatchStateFields.resource("WOOD")));
        assertEquals("10", requesterState.get(MatchStateFields.reservedResource("WOOD")));
        assertEquals(offer.id().toString(),
                recipientState.get(MatchStateFields.tradeOffer(0, "id")));
        assertEquals("0", recipientState.get(MatchStateFields.reservedResource("WOOD")));
        assertEquals("0", outsiderState.get(MatchStateFields.TRADE_OFFER_COUNT));
        assertFalse(outsiderState.keySet().stream()
                .anyMatch(key -> key.startsWith("trade.offers.0.")));
    }

    private static java.util.Set<String> indexedValues(
            Map<String, String> state,
            String group,
            String property
    ) {
        return state.entrySet().stream()
                .filter(entry -> entry.getKey().matches(group + "\\.\\d+\\." + property))
                .map(Map.Entry::getValue).collect(java.util.stream.Collectors.toSet());
    }

    private static boolean containsHex(Map<String, String> state, MapPosition position) {
        int count = Integer.parseInt(state.get(MatchStateFields.HEX_COUNT));
        for (int index = 0; index < count; index++) {
            if (String.valueOf(position.row()).equals(state.get(MatchStateFields.hex(index, "row")))
                    && String.valueOf(position.column()).equals(
                    state.get(MatchStateFields.hex(index, "column")))) return true;
        }
        return false;
    }

    private static int findIndex(
            Map<String, String> state,
            String countKey,
            String group,
            String property,
            String expected
    ) {
        int count = Integer.parseInt(state.get(countKey));
        for (int index = 0; index < count; index++) {
            String key = group + "." + index + "." + property;
            if (expected.equals(state.get(key))) return index;
        }
        return -1;
    }

    private static int findHexIndex(Map<String, String> state, MapPosition position) {
        int count = Integer.parseInt(state.get(MatchStateFields.HEX_COUNT));
        for (int index = 0; index < count; index++) {
            if (String.valueOf(position.row()).equals(state.get(MatchStateFields.hex(index, "row")))
                    && String.valueOf(position.column()).equals(
                    state.get(MatchStateFields.hex(index, "column")))) return index;
        }
        return -1;
    }

    private static String indexedPlayerRelation(Map<String, String> state, OwnerId playerId) {
        int count = Integer.parseInt(state.get(MatchStateFields.PLAYER_COUNT));
        for (int index = 0; index < count; index++) {
            if (playerId.toString().equals(state.get(MatchStateFields.player(index, "id")))) {
                return state.get(MatchStateFields.player(index, "relation"));
            }
        }
        throw new AssertionError("player is missing from projection");
    }
}
