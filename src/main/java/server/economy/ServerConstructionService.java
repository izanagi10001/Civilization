package server.economy;

import model.buildings.Building;
import model.buildings.BuildingType;
import model.buildings.TownHall;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.map.Hex;
import model.units.Builder;
import model.units.Unit;
import model.units.Worker;
import server.game.AuthoritativeMatchState;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;

import java.util.Objects;
import java.util.Optional;

public final class ServerConstructionService {
    public Optional<ActionRejection> constructionFailure(
            AuthoritativeMatchState match, OwnerId owner, String builderId, BuildingType type
    ) {
        if (type == null) return failure(ActionValidationCode.INVALID_ARGUMENT, "Unknown building type.");
        Optional<ActionRejection> invalidBuilder = builderFailure(match, owner, builderId);
        if (invalidBuilder.isPresent()) return invalidBuilder;
        Builder builder = (Builder) match.findUnit(builderId).orElseThrow();
        TownHall townHall = match.requirePlayer(owner).gameState().getPlayerTownHall();
        if (!townHall.getLevel().meets(type.getRequiredTownHallLevel())) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED,
                    type.getRequiredTownHallLevel().getDisplayName() + " is required.");
        }
        if (type.getRequiredTechnology() != null
                && !townHall.getTechnologyManager().isUnlocked(type.getRequiredTechnology())) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Research " + type.getRequiredTechnology().getDisplayName() + " first.");
        }
        if (!type.isPlacementValid(builder.getCurrentHex())) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, type.getPlacementRequirement());
        }
        if (!townHall.getTreasury().canAfford(type.getCost())) {
            return failure(ActionValidationCode.INSUFFICIENT_RESOURCES,
                    "The available treasury cannot pay the building cost.");
        }
        return Optional.empty();
    }

    public Optional<ActionRejection> builderFailure(
            AuthoritativeMatchState match, OwnerId owner, String builderId
    ) {
        Optional<ActionRejection> context = townHallFailure(match, owner);
        if (context.isPresent()) return context;
        Optional<ActionRejection> unitFailure = ownedUnitFailure(match, owner, builderId, Builder.class);
        if (unitFailure.isPresent()) return unitFailure;
        Builder builder = (Builder) match.findUnit(builderId).orElseThrow();
        Hex target = builder.getCurrentHex();
        Optional<ActionRejection> invalidTerritory = territoryFailure(match, owner, target);
        if (invalidTerritory.isPresent()) return invalidTerritory;
        if (target.getBuilding() != null) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "This hex already has a building.");
        }
        if (builder.getCharges() <= 0) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Builder has no construction charges.");
        }
        if (!builder.canBuild(1)) {
            return failure(ActionValidationCode.INSUFFICIENT_ACTION_POINTS,
                    "Construction requires one action point.");
        }
        return Optional.empty();
    }

    public Building construct(AuthoritativeMatchState match, OwnerId owner, String builderId, BuildingType type) {
        constructionFailure(match, owner, builderId, type).ifPresent(failure -> {
            throw new IllegalStateException(failure.message());
        });
        Builder builder = (Builder) match.findUnit(builderId).orElseThrow();
        var treasury = match.requirePlayer(owner).gameState().getPlayerTownHall().getTreasury();
        Building building = type.create(owner);
        if (!treasury.spend(type.getCost())) throw new IllegalStateException("Validated building cost changed.");
        if (!building.placeOn(builder.getCurrentHex())) {
            treasury.refund(type.getCost());
            throw new IllegalStateException("Validated building placement changed.");
        }
        builder.build(1);
        match.purgeDeadUnits();
        match.refreshExploration();
        return building;
    }

    public Optional<ActionRejection> workerFailure(
            AuthoritativeMatchState match, OwnerId owner, String workerId, String buildingId
    ) {
        Optional<ActionRejection> context = townHallFailure(match, owner);
        if (context.isPresent()) return context;
        Optional<ActionRejection> invalidUnit = ownedUnitFailure(match, owner, workerId, Worker.class);
        if (invalidUnit.isPresent()) return invalidUnit;
        Worker worker = (Worker) match.findUnit(workerId).orElseThrow();
        Building building = findBuilding(match, buildingId).orElse(null);
        if (building == null) return failure(ActionValidationCode.ENTITY_NOT_FOUND, "Building does not exist.");
        if (!building.isOwnedBy(owner)) return failure(ActionValidationCode.NOT_OWNER, "You do not own this building.");
        if (!building.isOperationalAt(match.requirePlayer(owner).gameState().getCurrentTurn())) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Building is not operational.");
        }
        if (building.getCurrentHex() != worker.getCurrentHex()) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Worker must stand on the building's hex.");
        }
        Optional<ActionRejection> invalidTerritory = territoryFailure(match, owner, worker.getCurrentHex());
        if (invalidTerritory.isPresent()) return invalidTerritory;
        if (worker.isWorking()) return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Worker is already stationed.");
        if (building.getStationedWorkers().size() >= building.getWorkerCapacity()) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Building has no free worker slot.");
        }
        if (!worker.canStation(1)) {
            return failure(ActionValidationCode.INSUFFICIENT_ACTION_POINTS, "Stationing requires one action point.");
        }
        return Optional.empty();
    }

    public Optional<ActionRejection> townHallFailure(AuthoritativeMatchState match, OwnerId owner) {
        if (!match.containsPlayer(owner)) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Player is not part of this match.");
        }
        if (!match.activePlayerId().equals(owner)) {
            return failure(ActionValidationCode.NOT_ACTIVE_PLAYER, "Wait for your turn.");
        }
        var state = match.requirePlayer(owner).gameState();
        TownHall townHall = state.getPlayerTownHall();
        if (!townHall.isOwnedBy(owner) || !townHall.isOperationalAt(state.getCurrentTurn())
                || !isMapHex(match, townHall.getCurrentHex())
                || townHall.getCurrentHex().getBuilding() != townHall) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "An operational owned Town Hall is required.");
        }
        return Optional.empty();
    }

    public Optional<Building> findBuilding(AuthoritativeMatchState match, String buildingId) {
        if (buildingId == null || buildingId.isBlank()) return Optional.empty();
        return match.gameMap().getAllHexes().stream().filter(Objects::nonNull)
                .map(Hex::getBuilding).filter(Objects::nonNull)
                .filter(building -> building.getId().toString().equals(buildingId.trim())).findFirst();
    }

    private Optional<ActionRejection> ownedUnitFailure(
            AuthoritativeMatchState match, OwnerId owner, String unitId, Class<? extends Unit> type
    ) {
        Unit unit = match.findUnit(unitId).orElse(null);
        if (unit == null) return failure(ActionValidationCode.ENTITY_NOT_FOUND, "Unit does not exist.");
        if (!unit.isOwnedBy(owner)) return failure(ActionValidationCode.NOT_OWNER, "You do not own this unit.");
        if (!type.isInstance(unit)) {
            return failure(ActionValidationCode.INVALID_ARGUMENT, "This action requires a " + type.getSimpleName() + '.');
        }
        if (!unit.isAlive() || !isMapHex(match, unit.getCurrentHex())
                || unit.getCurrentHex().findUnit(unit.getId()).orElse(null) != unit
                || match.requirePlayer(owner).gameState().findUnit(unit.getId()).orElse(null) != unit) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Unit is not alive on the authoritative map.");
        }
        return Optional.empty();
    }

    private Optional<ActionRejection> territoryFailure(AuthoritativeMatchState match, OwnerId owner, Hex hex) {
        if (match.territoryOwner(new MapPosition(hex.getRow(), hex.getCol())).filter(owner::equals).isEmpty()) {
            return failure(ActionValidationCode.NOT_OWNER, "This hex is outside your territory.");
        }
        if (hex.getUnits().stream().anyMatch(unit -> unit.isAlive() && !unit.isOwnedBy(owner))) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "Another player's unit occupies this hex.");
        }
        if (!match.requirePlayer(owner).gameState().isPlayerAllowedToUse(hex)) {
            return failure(ActionValidationCode.ACTION_NOT_PERMITTED, "A neutral tribe controls this area.");
        }
        return Optional.empty();
    }

    private static boolean isMapHex(AuthoritativeMatchState match, Hex hex) {
        return hex != null && match.gameMap().getHex(hex.getRow(), hex.getCol()) == hex;
    }

    private static Optional<ActionRejection> failure(ActionValidationCode code, String message) {
        return Optional.of(new ActionRejection(code, message));
    }
}
