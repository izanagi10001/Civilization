package server.item;

import model.climate.MapPosition;
import model.entity.EntityId;
import model.entity.OwnerId;
import model.item.ConsumableItem;
import model.item.ConsumableItemType;
import model.map.Hex;
import model.movement.TerrainTraversalRules;
import model.technology.TechnologyType;
import model.units.MilitaryUnit;
import model.units.Unit;
import model.units.Worker;
import server.game.AuthoritativeMatchState;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ServerItemUseService {
    public Optional<ActionRejection> failure(AuthoritativeMatchState match, OwnerId playerId,
                                             String itemId, String unitId, String row, String column) {
        Objects.requireNonNull(match, "match");
        if (!match.containsPlayer(playerId)) return reject(ActionValidationCode.NOT_OWNER, "Player is not in this match.");
        if (!match.activePlayerId().equals(playerId)) {
            return reject(ActionValidationCode.NOT_ACTIVE_PLAYER, "Items can only be used during your turn.");
        }
        EntityId parsedItem = parseId(itemId).orElse(null);
        if (parsedItem == null) return reject(ActionValidationCode.INVALID_ARGUMENT, "itemId is invalid.");
        ConsumableItem item = match.requirePlayer(playerId).itemInventory().find(parsedItem).orElse(null);
        if (item == null) return reject(ActionValidationCode.ENTITY_NOT_FOUND, "This item is not in your inventory.");
        Unit unit = match.findUnit(unitId).orElse(null);
        if (unit == null || !unit.isAlive() || unit.getCurrentHex() == null) {
            return reject(ActionValidationCode.ENTITY_NOT_FOUND, "The selected unit is unavailable.");
        }
        if (!unit.isOwnedBy(playerId)) return reject(ActionValidationCode.NOT_OWNER, "Select one of your own units.");
        int turn = match.requirePlayer(playerId).gameState().getCurrentTurn();
        if (!unit.canReceiveItemInTurn(turn)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "A unit can benefit from only one item in each turn.");
        }
        if (item.getType() == ConsumableItemType.COMBAT && !(unit instanceof MilitaryUnit)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "The Combat item requires a military unit.");
        }
        if (item.getType() != ConsumableItemType.TELEPORT) return Optional.empty();
        if (unit instanceof Worker worker && worker.isWorking()) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Release this Worker before teleporting it.");
        }
        Optional<MapPosition> position = position(row, column);
        if (position.isEmpty()) return reject(ActionValidationCode.INVALID_ARGUMENT,
                "Teleport requires a valid target row and column.");
        Hex destination = match.gameMap().getHex(position.orElseThrow().row(), position.orElseThrow().column());
        if (destination == null || destination == unit.getCurrentHex()) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Select another valid destination.");
        }
        if (!match.visibleHexes(playerId).contains(position.orElseThrow())) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Teleport cannot target a hex currently hidden by Fog of War.");
        }
        var game = match.requirePlayer(playerId).gameState();
        if (game.getClimateState().isTerrainBlocked(position.orElseThrow(), game.getCurrentTurn())) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "A natural disaster blocks this destination.");
        }
        boolean sailing = game.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.SAILING);
        if (!TerrainTraversalRules.canEnter(unit, destination, sailing)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "This terrain is not traversable by this unit.");
        }
        if (destination.hasUnits() || !destination.canAcceptUnit(unit)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Teleport destinations must contain no units.");
        }
        return Optional.empty();
    }

    public ConsumableItem use(AuthoritativeMatchState match, OwnerId playerId,
                              String itemId, String unitId, String row, String column) {
        failure(match, playerId, itemId, unitId, row, column).ifPresent(rejection -> {
            throw new IllegalStateException(rejection.message());
        });
        EntityId parsedItem = parseId(itemId).orElseThrow();
        var inventory = match.requirePlayer(playerId).itemInventory();
        ConsumableItem item = inventory.find(parsedItem).orElseThrow();
        Unit unit = match.findUnit(unitId).orElseThrow();
        int turn = match.requirePlayer(playerId).gameState().getCurrentTurn();
        if (item.getType() == ConsumableItemType.TELEPORT) {
            MapPosition target = position(row, column).orElseThrow();
            if (!unit.relocateByHazard(match.gameMap().getHex(target.row(), target.column()))) {
                throw new IllegalStateException("Validated teleport failed.");
            }
            match.refreshExploration();
        }
        if (!unit.applyItemEffect(item.getType(), turn)) throw new IllegalStateException("Validated item effect failed.");
        if (!inventory.remove(parsedItem)) throw new IllegalStateException("Validated item consumption failed.");
        return item;
    }

    private static Optional<EntityId> parseId(String value) {
        try { return Optional.of(EntityId.parse(value)); }
        catch (IllegalArgumentException | NullPointerException invalid) { return Optional.empty(); }
    }

    private static Optional<MapPosition> position(String row, String column) {
        try {
            int parsedRow = Integer.parseInt(row);
            int parsedColumn = Integer.parseInt(column);
            return parsedRow < 0 || parsedColumn < 0 ? Optional.empty()
                    : Optional.of(new MapPosition(parsedRow, parsedColumn));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    private static Optional<ActionRejection> reject(ActionValidationCode code, String message) {
        return Optional.of(new ActionRejection(code, message, Map.of()));
    }
}
