package client.match;

import client.state.ClientState;
import org.junit.jupiter.api.Test;
import protocol.message.StateUpdateBroadcast;
import server.game.AuthoritativeMatchState;
import server.game.MatchTestAccess;
import server.visibility.MatchStateProjector;

import java.util.Map;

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
}
