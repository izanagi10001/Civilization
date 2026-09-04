package util.save;

import model.buildings.Building;
import model.entity.EntityId;
import model.entity.Identifiable;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.resources.Inventory;
import model.resources.ResourceType;
import model.tribe.Tribe;
import model.units.Unit;
import model.units.UnitDomain;
import model.units.Worker;
import model.climate.TerrainBlockage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public final class GameStateValidator {
    public List<String> validate(GameState state) {
        List<String> errors = new ArrayList<>();
        if (state == null) {
            errors.add("Game state is missing");
            return List.copyOf(errors);
        }
        if (state.getCurrentTurn() <= 0) errors.add("Current turn is invalid");
        validateIdentities(state, errors);
        validateTreasury(state, errors);
        validateMapAndBuildings(state, errors);
        validateUnits(state, errors);
        validateTribes(state, errors);
        validateEdges(state, errors);
        validateTerrainBlockages(state, errors);
        return List.copyOf(errors);
    }

    public void requireValid(GameState state) {
        List<String> errors = validate(state);
        if (!errors.isEmpty()) throw new IllegalStateException(String.join("; ", errors));
    }

    private void validateIdentities(GameState state, List<String> errors) {
        Set<Identifiable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<EntityId> identifiers = new HashSet<>();
        validateIdentity(state, "Game", visited, identifiers, errors);
        state.getActiveUnits().forEach(unit -> validateIdentity(unit, "Unit", visited, identifiers, errors));
        state.getTribes().forEach(tribe -> {
            validateIdentity(tribe, "Tribe", visited, identifiers, errors);
            validateIdentity(tribe.getCamp(), "Tribe camp", visited, identifiers, errors);
            tribe.getMission().ifPresent(mission ->
                    validateIdentity(mission, "Tribe mission", visited, identifiers, errors));
        });
        for (Hex hex : state.getGameMap().getAllHexes()) {
            if (hex == null) continue;
            validateIdentity(hex.getBuilding(), "Building", visited, identifiers, errors);
            validateIdentity(hex.getRoad().orElse(null), "Road", visited, identifiers, errors);
        }
        for (HexEdge edge : state.getGameMap().getEdges()) {
            validateIdentity(edge.getWall().orElse(null), "Wall", visited, identifiers, errors);
        }
    }

    private void validateIdentity(Identifiable entity, String label, Set<Identifiable> visited,
                                  Set<EntityId> identifiers, List<String> errors) {
        if (entity == null || !visited.add(entity)) return;
        if (entity.getId() == null) {
            errors.add(label + " identifier is missing");
        } else if (!identifiers.add(entity.getId())) {
            errors.add("Duplicate entity identifier");
        }
        if (entity.getCreatedAt() == null) errors.add(label + " creation time is missing");
    }

    private void validateTreasury(GameState state, List<String> errors) {
        for (ResourceType type : List.of(ResourceType.FOOD, ResourceType.WOOD,
                ResourceType.STONE, ResourceType.IRON)) {
            Inventory inventory = state.getPlayerTownHall().getTreasury().getInventory(type);
            if (inventory.getAmount() < 0 || inventory.getAmount() > inventory.getMaxCapacity()) {
                errors.add(type + " inventory exceeds its capacity");
            }
        }
    }

    private void validateMapAndBuildings(GameState state, List<String> errors) {
        GameMap map = state.getGameMap();
        if (map.getHeight() <= 0 || map.getWidth() <= 0) {
            errors.add("Map dimensions are invalid");
            return;
        }
        Set<EntityId> buildingIds = new HashSet<>();
        for (int row = 0; row < map.getHeight(); row++) {
            for (int column = 0; column < map.getWidth(); column++) {
                Hex hex = map.getHex(row, column);
                if (hex == null) continue;
                if (hex.getRow() != row || hex.getCol() != column) {
                    errors.add("Hex coordinates do not match the map grid");
                }
                Building building = hex.getBuilding();
                if (building == null) continue;
                if (!building.isActive() || building.getCurrentHex() != hex) {
                    errors.add("Building reference is detached from its hex");
                }
                if (!buildingIds.add(building.getId())) errors.add("Duplicate building identifier");
            }
        }
        Building townHall = state.getPlayerTownHall();
        if (!townHall.isOwnedBy(state.getPlayerId())) errors.add("Town Hall owner is invalid");
        if (townHall.isActive()) {
            Hex townHex = townHall.getCurrentHex();
            if (!belongsToMap(map, townHex) || townHex.getBuilding() != townHall) {
                errors.add("Town Hall reference is detached from the map");
            }
        }
    }

    private void validateUnits(GameState state, List<String> errors) {
        GameMap map = state.getGameMap();
        Set<Unit> unitsByIdentity = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<EntityId> unitIds = new HashSet<>();
        for (Unit unit : state.getActiveUnits()) {
            if (unit == null || !unit.isAlive()) {
                errors.add("Active unit list contains an invalid unit");
                continue;
            }
            if (!unitsByIdentity.add(unit) || !unitIds.add(unit.getId())) errors.add("Duplicate unit identifier");
            Hex currentHex = unit.getCurrentHex();
            if (!belongsToMap(map, currentHex) || !currentHex.containsUnit(unit)) {
                errors.add("Unit reference is detached from its hex");
            }
            if (currentHex != null && unit.getDomain() == UnitDomain.NAVAL
                    && currentHex.getTerrainType() != TerrainType.SEA) {
                errors.add("Naval unit is outside Sea terrain");
            }
            if (unit instanceof Worker worker) validateWorker(state, worker, errors);
        }
        for (Hex hex : map.getAllHexes()) {
            if (hex == null) continue;
            for (Unit unit : hex.getUnits()) {
                if (!unitsByIdentity.contains(unit) || unit.getCurrentHex() != hex) {
                    errors.add("Hex contains a unit outside the active unit aggregate");
                }
            }
            Building building = hex.getBuilding();
            if (building == null) continue;
            for (Worker worker : building.getStationedWorkers()) {
                if (!unitsByIdentity.contains(worker) || worker.getWorkplace() != building
                        || worker.getCurrentHex() != hex || !worker.isWorking()) {
                    errors.add("Stationed Worker reference is invalid");
                }
            }
        }
    }

    private void validateWorker(GameState state, Worker worker, List<String> errors) {
        if (!worker.isWorking()) {
            if (worker.getWorkplace() != null) errors.add("Idle Worker still references a workplace");
            return;
        }
        Building workplace = worker.getWorkplace();
        if (workplace == null || workplace.getCurrentHex() != worker.getCurrentHex()
                || !workplace.getStationedWorkers().contains(worker)
                || state.findBuilding(workplace.getId()).orElse(null) != workplace) {
            errors.add("Working Worker has an invalid workplace reference");
        }
    }

    private void validateTribes(GameState state, List<String> errors) {
        Set<EntityId> tribeIds = new HashSet<>();
        for (Tribe tribe : state.getTribes()) {
            if (tribe == null || !tribeIds.add(tribe.getId())) {
                errors.add("Duplicate or missing tribe identifier");
                continue;
            }
            if (!belongsToMap(state.getGameMap(), tribe.getCampHex())) {
                errors.add("Tribe camp hex is outside the map");
            }
            if (!tribe.isDefeated()
                    && (tribe.getCampHex().getBuilding() != tribe.getCamp()
                    || tribe.getCamp().getCurrentHex() != tribe.getCampHex())) {
                errors.add("Tribe camp reference is invalid");
            }
            if (tribe.getBehaviorStrategy() == null || tribe.getRelationState() == null) {
                errors.add("Tribe behavior or relation state is missing");
            }
        }
    }

    private void validateEdges(GameState state, List<String> errors) {
        GameMap map = state.getGameMap();
        Set<EntityId> roadIds = new HashSet<>();
        for (Hex hex : map.getAllHexes()) {
            if (hex == null) continue;
            Road road = hex.getRoad().orElse(null);
            if (road != null && (!road.isActive() || road.getCurrentHex() != hex || !roadIds.add(road.getId()))) {
                errors.add("Road reference is invalid");
            }
        }
        Set<EntityId> wallIds = new HashSet<>();
        for (HexEdge edge : map.getEdges()) {
            if (!belongsToMap(map, edge.getFirstHex()) || !belongsToMap(map, edge.getSecondHex())) {
                errors.add("Map edge references an external hex");
            }
            Wall wall = edge.getWall().orElse(null);
            if (wall != null && (!wall.isActive() || wall.getCurrentEdge() != edge
                    || !edge.contains(wall.getProtectedHex()) || !wallIds.add(wall.getId()))) {
                errors.add("Wall reference is invalid");
            }
        }
    }

    private boolean belongsToMap(GameMap map, Hex hex) {
        return hex != null && map.getHex(hex.getRow(), hex.getCol()) == hex;
    }

    private void validateTerrainBlockages(GameState state, List<String> errors) {
        for (TerrainBlockage blockage : state.getClimateState()
                .getActiveTerrainBlockages(state.getCurrentTurn())) {
            if (state.getGameMap().getHex(blockage.position().row(), blockage.position().column()) == null) {
                errors.add("Natural-disaster blockage is outside the map");
            }
        }
    }
}
