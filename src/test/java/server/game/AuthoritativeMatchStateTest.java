package server.game;

import model.entity.OwnerId;
import model.climate.MapPosition;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import server.diplomacy.AllianceRequest;
import server.diplomacy.AllianceRequestId;

import java.util.UUID;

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

    @Test
    void alliedVisionIsDirectSharedAndRevokedWithoutErasingExploration() {
        AuthoritativeMatchState match = MatchTestFactory.create(3).state();
        OwnerId first = match.players().get(0).playerId();
        OwnerId second = match.players().get(1).playerId();
        OwnerId third = match.players().get(2).playerId();
        MapPosition secondCapital = capitalPosition(match, second);
        MapPosition thirdCapital = capitalPosition(match, third);

        assertFalse(match.visibleHexes(first).contains(secondCapital));
        acceptAlliance(match, first, second, "first-second");

        assertEquals(java.util.List.of(second), match.alliesOf(first));
        assertTrue(match.visibleHexes(first).contains(secondCapital));
        assertTrue(match.requirePlayer(first).hasExplored(secondCapital));

        acceptAlliance(match, second, third, "second-third");

        assertFalse(match.alliesOf(first).contains(third));
        assertFalse(match.visibleHexes(first).contains(thirdCapital));

        assertTrue(match.breakAlliance(first, second));

        assertFalse(match.visibleHexes(first).contains(secondCapital));
        assertTrue(match.requirePlayer(first).hasExplored(secondCapital));
    }

    private static void acceptAlliance(
            AuthoritativeMatchState match,
            OwnerId requester,
            OwnerId recipient,
            String seed
    ) {
        AllianceRequest request = new AllianceRequest(
                new AllianceRequestId(UUID.nameUUIDFromBytes(seed.getBytes())),
                MatchTestFactory.NOW, requester, recipient);
        match.requestAlliance(request);
        assertTrue(match.acceptAlliance(request.id(), recipient));
    }

    private static MapPosition capitalPosition(AuthoritativeMatchState match, OwnerId playerId) {
        var hex = match.requirePlayer(playerId).gameState().getPlayerTownHall().getCurrentHex();
        return new MapPosition(hex.getRow(), hex.getCol());
    }
}
