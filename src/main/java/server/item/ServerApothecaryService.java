package server.item;

import model.buildings.Apothecary;
import model.buildings.Building;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.item.ConsumableItemType;
import model.map.Hex;
import model.map.TerrainType;
import model.units.Builder;
import model.units.Unit;
import server.game.AuthoritativeMatchState;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class ServerApothecaryService {
    public Optional<ActionRejection> constructionFailure(
            AuthoritativeMatchState match,
            OwnerId playerId,
            String builderId
    ) {
        Optional<ActionRejection> playerFailure = playerFailure(match, playerId);
        if (playerFailure.isPresent()) return playerFailure;
        Unit unit = match.findUnit(builderId).orElse(null);
        if (unit == null || !unit.isAlive()) {
            return reject(ActionValidationCode.ENTITY_NOT_FOUND, "The selected Builder does not exist.");
        }
        if (!unit.isOwnedBy(playerId)) {
            return reject(ActionValidationCode.NOT_OWNER, "You can only build with your own Builder.");
        }
        if (!(unit instanceof Builder builder)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Only a Builder can construct an Apothecary.");
        }
        Hex hex = builder.getCurrentHex();
        if (hex == null || match.gameMap().getHex(hex.getRow(), hex.getCol()) != hex
                || !hex.containsUnit(builder)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "The Builder must be placed on this map.");
        }
        if (match.territoryOwner(new MapPosition(hex.getRow(), hex.getCol()))
                .filter(playerId::equals).isEmpty()) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Build within your own territory.");
        }
        if (hex.getTerrainType() != TerrainType.PLAINS) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "An Apothecary requires a Plains hex.");
        }
        if (hex.getBuilding() != null) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "This hex already contains a building.");
        }
        if (!match.requirePlayer(playerId).gameState().isPlayerAllowedToUse(hex)
                || hex.getUnits().stream().anyMatch(occupant -> !occupant.isOwnedBy(playerId))) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Another faction controls this location.");
        }
        TownHall town = match.requirePlayer(playerId).gameState().getPlayerTownHall();
        if (!town.getLevel().meets(TownHallLevel.SETTLEMENT)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Town Hall level 2 is required.");
        }
        if (builder.getActionPoints() < 1) {
            return reject(ActionValidationCode.INSUFFICIENT_ACTION_POINTS, "Construction requires 1 Action Point.");
        }
        if (builder.getCharges() < 1) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "The Builder has no construction charges.");
        }
        if (!town.getTreasury().canAfford(Apothecary.CONSTRUCTION_COST)) {
            return reject(ActionValidationCode.INSUFFICIENT_RESOURCES,
                    "An Apothecary costs 30 Wood and 20 Stone.");
        }
        return Optional.empty();
    }

    public Optional<ActionRejection> productionFailure(
            AuthoritativeMatchState match,
            OwnerId playerId,
            String buildingId,
            ConsumableItemType itemType
    ) {
        Optional<ActionRejection> playerFailure = playerFailure(match, playerId);
        if (playerFailure.isPresent()) return playerFailure;
        if (itemType == null) {
            return reject(ActionValidationCode.INVALID_ARGUMENT, "Select TELEPORT, MOVEMENT or COMBAT.");
        }
        Building building = findBuilding(match, buildingId).orElse(null);
        if (building == null || !building.isActive()) {
            return reject(ActionValidationCode.ENTITY_NOT_FOUND, "The selected Apothecary does not exist.");
        }
        if (!building.isOwnedBy(playerId)) {
            return reject(ActionValidationCode.NOT_OWNER, "You can only use your own Apothecary.");
        }
        if (!(building instanceof Apothecary apothecary)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "The selected building is not an Apothecary.");
        }
        int turn = match.requirePlayer(playerId).gameState().getCurrentTurn();
        if (!apothecary.isOperationalAt(turn)) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "This Apothecary is temporarily disabled.");
        }
        if (!apothecary.getProductionQueue().canAcceptOrder()) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "This Apothecary already has an active order.");
        }
        if (!match.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury()
                .canAfford(itemType.getCost())) {
            return reject(ActionValidationCode.INSUFFICIENT_RESOURCES,
                    "The available treasury resources cannot cover this item.");
        }
        return Optional.empty();
    }

    public Apothecary construct(AuthoritativeMatchState match, OwnerId playerId, String builderId) {
        requireAllowed(constructionFailure(match, playerId, builderId));
        Builder builder = (Builder) match.findUnit(builderId).orElseThrow();
        var treasury = match.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
        Apothecary building = new Apothecary(playerId);
        if (!treasury.spend(Apothecary.CONSTRUCTION_COST)) {
            throw new IllegalStateException("validated construction resources became unavailable");
        }
        if (!building.placeOn(builder.getCurrentHex())) {
            treasury.refund(Apothecary.CONSTRUCTION_COST);
            throw new IllegalStateException("validated construction placement failed");
        }
        builder.build(1);
        match.purgeDeadUnits();
        match.refreshExploration();
        return building;
    }

    public Apothecary queue(
            AuthoritativeMatchState match,
            OwnerId playerId,
            String buildingId,
            ConsumableItemType itemType,
            Instant createdAt
    ) {
        Objects.requireNonNull(createdAt, "createdAt");
        requireAllowed(productionFailure(match, playerId, buildingId, itemType));
        Apothecary building = (Apothecary) findBuilding(match, buildingId).orElseThrow();
        var treasury = match.requirePlayer(playerId).gameState().getPlayerTownHall().getTreasury();
        if (!building.queueItem(itemType, treasury, createdAt)) {
            throw new IllegalStateException("validated item order failed");
        }
        return building;
    }

    private static Optional<Building> findBuilding(AuthoritativeMatchState match, String buildingId) {
        if (buildingId == null || buildingId.isBlank()) return Optional.empty();
        return match.gameMap().getAllHexes().stream().map(Hex::getBuilding)
                .filter(Objects::nonNull).filter(building -> building.getId().toString().equals(buildingId))
                .findFirst();
    }

    private static Optional<ActionRejection> playerFailure(AuthoritativeMatchState match, OwnerId playerId) {
        Objects.requireNonNull(match, "match");
        if (!match.containsPlayer(playerId)) {
            return reject(ActionValidationCode.NOT_OWNER, "You are not part of this match.");
        }
        if (!match.activePlayerId().equals(playerId)) {
            return reject(ActionValidationCode.NOT_ACTIVE_PLAYER, "Wait for your turn.");
        }
        var state = match.requirePlayer(playerId).gameState();
        if (!state.getPlayerTownHall().isActive()) {
            return reject(ActionValidationCode.ACTION_NOT_PERMITTED, "Your Town Hall has been destroyed.");
        }
        return Optional.empty();
    }

    private static Optional<ActionRejection> reject(ActionValidationCode code, String message) {
        return Optional.of(new ActionRejection(code, message));
    }

    private static void requireAllowed(Optional<ActionRejection> failure) {
        if (failure.isPresent()) throw new IllegalStateException(failure.orElseThrow().message());
    }
}
