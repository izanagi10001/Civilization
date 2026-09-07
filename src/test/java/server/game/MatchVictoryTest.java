package server.game;

import org.junit.jupiter.api.Test;
import server.persistence.MatchSaveCodec;

import static org.junit.jupiter.api.Assertions.*;

class MatchVictoryTest {
    @Test
    void destroyingLastEnemyTownHallEliminatesItsArmyAndFinishesMatch() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer host = match.players().get(0);
        MatchPlayer guest = match.players().get(1);
        guest.gameState().getPlayerTownHall().destroy();

        match.resolveDefeatedPlayers();

        assertTrue(match.finished());
        assertTrue(match.isEliminated(guest.playerId()));
        assertEquals(host.playerId(), match.winnerId().orElseThrow());
        assertTrue(guest.gameState().getActiveUnits().isEmpty());
        assertThrows(IllegalStateException.class, () -> match.endTurn(host.playerId()));
    }

    @Test
    void victoryStateSurvivesSaveAndLoad() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        match.players().get(1).gameState().getPlayerTownHall().destroy();
        match.resolveDefeatedPlayers();

        AuthoritativeMatchState restored = new MatchSaveCodec().decode(
                new MatchSaveCodec().encode(match, match.revision()));

        assertEquals(MatchStatus.FINISHED, restored.status());
        assertEquals(match.winnerId(), restored.winnerId());
        assertEquals(match.eliminatedPlayers(), restored.eliminatedPlayers());
    }

    @Test
    void turnCycleSkipsAnEliminatedPlayerWithoutProcessingDestroyedTownHall() {
        AuthoritativeMatchState match = MatchTestAccess.threePlayerMatch();
        MatchPlayer host = match.players().get(0);
        MatchPlayer eliminated = match.players().get(1);
        MatchPlayer survivor = match.players().get(2);
        int eliminatedTurn = eliminated.gameState().getCurrentTurn();
        eliminated.gameState().getPlayerTownHall().destroy();
        match.resolveDefeatedPlayers();

        assertDoesNotThrow(() -> match.endTurn(host.playerId(), MatchTestFactory.NOW));

        assertEquals(survivor.playerId(), match.activePlayerId());
        assertEquals(eliminatedTurn, eliminated.gameState().getCurrentTurn());
        assertEquals(2, host.gameState().getCurrentTurn());
        assertFalse(match.finished());
    }
}
