package server.item;

import model.buildings.Apothecary;
import model.map.Hex;
import server.game.MatchPlayer;

import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;

public final class ApothecaryTurnProcessor {
    public void completeTurn(MatchPlayer player, int endingTurn, Instant completedAt) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(completedAt, "completedAt");
        player.gameState().getGameMap().getAllHexes().stream()
                .map(Hex::getBuilding).filter(Apothecary.class::isInstance)
                .map(Apothecary.class::cast).filter(building -> building.isOwnedBy(player.playerId()))
                .filter(building -> building.isOperationalAt(endingTurn))
                .sorted(Comparator.comparing(building -> building.getId().toString()))
                .forEach(building -> building.progressProduction(completedAt)
                        .ifPresent(player.itemInventory()::add));
        player.gameState().getPlayerUnits().forEach(unit -> unit.clearItemEffect(endingTurn));
    }
}
