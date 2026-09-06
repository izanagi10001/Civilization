package server.game;

import model.entity.OwnerId;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthoritativeMatchStateTest {
    @Test
    void factoryCreatesAnIsolatedEconomyAndFairStartingArmyForEveryPlayer() {
        AuthoritativeMatchState match = MatchTestFactory.create(4).state();

        assertEquals(4, match.players().size());
        assertEquals(match.players().get(0).playerId(), match.activePlayerId());
        assertEquals(1, match.round());
        assertEquals(1, match.revision());
        assertEquals(28, match.territoryOwners().size());
        match.players().forEach(player -> {
            assertEquals(5, player.gameState().getPlayerUnits().size());
            assertNotNull(player.gameState().getPlayerTownHall().getCurrentHex());
            assertEquals(50, player.gameState().getPlayerTownHall().getTreasury()
                    .getAmount(ResourceType.FOOD));
            assertEquals(50, player.gameState().getPlayerTownHall().getTreasury()
                    .getAmount(ResourceType.WOOD));
            assertFalse(player.exploredHexes().isEmpty());
        });
    }

    @Test
    void endTurnAdvancesExactlyOnePlayerAndWrapsTheRound() {
        AuthoritativeMatchState match = MatchTestFactory.create(2).state();
        OwnerId first = match.activePlayerId();
        OwnerId second = match.turnOrder().get(1);

        match.endTurn(first);

        assertEquals(second, match.activePlayerId());
        assertEquals(1, match.round());
        assertEquals(2, match.revision());
        assertEquals(2, match.requirePlayer(first).gameState().getCurrentTurn());
        assertThrows(IllegalStateException.class, () -> match.endTurn(first));

        match.endTurn(second);

        assertEquals(first, match.activePlayerId());
        assertEquals(2, match.round());
        assertEquals(3, match.revision());
        assertTrue(match.requirePlayer(second).gameState().getCurrentTurn() >= 2);
    }
}
