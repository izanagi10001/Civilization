package server.visibility;

import model.buildings.TownHall;
import model.climate.MapPosition;
import model.entity.OwnerId;
import org.junit.jupiter.api.Test;
import protocol.message.StateUpdateBroadcast;
import protocol.state.MatchStateFields;
import server.game.AuthoritativeMatchState;
import server.game.MatchPlayer;
import server.game.MatchTestAccess;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;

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
}
