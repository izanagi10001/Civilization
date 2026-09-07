package server.game;

import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import server.cheat.ServerCheatService;

import static org.junit.jupiter.api.Assertions.*;

class ServerCheatServiceTest {
    @Test
    void hostCanUseTheThreeSupportedCheats() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer host = match.players().get(0);
        var service = new ServerCheatService();
        int food = host.gameState().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD);
        host.gameState().getActiveUnits().forEach(unit -> unit.decreaseActionPoints(100));

        service.execute(match, host.playerId(), "/greedisgood");
        service.execute(match, host.playerId(), "/marco");
        service.execute(match, host.playerId(), "/redbull");

        assertEquals(food + 500,
                host.gameState().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(match.gameMap().getAllHexes().size(), match.visibleHexes(host.playerId()).size());
        assertTrue(host.gameState().getActiveUnits().stream()
                .allMatch(unit -> unit.getActionPoints() == unit.getMaxActionPoints()));
    }

    @Test
    void nonHostAndUnknownCommandsAreRejectedWithoutMutation() {
        AuthoritativeMatchState match = MatchTestAccess.twoPlayerMatch();
        MatchPlayer host = match.players().get(0);
        MatchPlayer guest = match.players().get(1);
        var service = new ServerCheatService();
        int food = host.gameState().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD);

        assertTrue(service.failure(match, guest.playerId(), "/greedisgood").isPresent());
        assertTrue(service.failure(match, host.playerId(), "/unknown").isPresent());
        assertEquals(food, host.gameState().getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
    }

    @Test
    void eliminatedHostCannotUseCheatsWhileOtherPlayersContinue() {
        AuthoritativeMatchState match = MatchTestAccess.threePlayerMatch();
        MatchPlayer host = match.players().get(0);
        host.gameState().getPlayerTownHall().destroy();
        match.resolveDefeatedPlayers();

        assertTrue(new ServerCheatService().failure(match, host.playerId(), "/marco").isPresent());
        assertFalse(match.hasFullMapVision(host.playerId()));
        assertFalse(match.finished());
    }
}
