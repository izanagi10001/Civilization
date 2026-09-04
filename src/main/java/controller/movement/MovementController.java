package controller.movement;
import model.map.GameMap;
import model.map.Hex;
import model.units.Unit;
import model.units.Worker;
import model.units.Explorer;
import model.game.GameState;
import model.map.TerrainType;
import model.map.HexUtils;
import model.movement.TerrainTraversalRules;
import model.technology.TechnologyType;
import model.units.UnitDomain;
import model.climate.MapPosition;

import java.util.Map;
import java.util.Objects;

public class MovementController {
    private final GameMap gameMap;
    private final GameState state;
    public MovementController(GameMap gameMap) {
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.state = null;
    }

    public MovementController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
        this.gameMap = state.getGameMap();
    }

    public boolean moveUnit(Unit unit, Hex target) {
        MovementAvailability availability = getMovementAvailability(unit, target);
        if (!availability.available()) return false;
        boolean enteringSea = unit.getDomain() == UnitDomain.LAND
                && unit.getCurrentHex().getTerrainType() != TerrainType.SEA
                && target.getTerrainType() == TerrainType.SEA;
        if (!unit.move(target, availability.actionPointCost(), gameMap.getGrid())) return false;
        if (enteringSea) unit.decreaseActionPoints(unit.getActionPoints());
        return true;
    }

    public MovementAvailability getMovementAvailability(Unit unit, Hex target) {
        if (unit == null) return MovementAvailability.unavailable("Select a unit first.");
        if (target == null) return MovementAvailability.unavailable("Choose a valid destination hex.");
        if (!unit.isAlive() || unit.getCurrentHex() == null) {
            return MovementAvailability.unavailable("This unit is no longer available.");
        }
        if (unit.getCurrentHex() == target) {
            return MovementAvailability.unavailable("The unit is already on this hex.");
        }
        if (unit instanceof Worker worker && worker.isWorking()) {
            return MovementAvailability.unavailable("Release this Worker from its facility before moving.");
        }
        if (state != null && state.getClimateState().isTerrainBlocked(
                new MapPosition(target.getRow(), target.getCol()), state.getCurrentTurn())) {
            return MovementAvailability.unavailable("This hex is temporarily blocked by a natural disaster.");
        }
        if (!target.isDiscovered() && !(unit instanceof Explorer)) {
            return MovementAvailability.unavailable("Only an Explorer can enter an undiscovered hex.");
        }
        boolean sailingUnlocked = state != null && state.isPlayerOwned(unit)
                && state.getPlayerTownHall().getTechnologyManager().isUnlocked(TechnologyType.SAILING);
        if (!TerrainTraversalRules.canEnter(unit, target, sailingUnlocked)) {
            if (unit.getDomain() == UnitDomain.NAVAL) {
                return MovementAvailability.unavailable("Naval units can move only on Sea hexes.");
            }
            if (target.getTerrainType() == TerrainType.SEA) {
                return MovementAvailability.unavailable("Research Sailing before entering Sea.");
            }
            return MovementAvailability.unavailable(target.getTerrainType().getDisplayName() + " is impassable.");
        }
        if (!target.canAcceptUnit(unit)) {
            return MovementAvailability.unavailable("This hex is occupied by an enemy or has reached its stack limit.");
        }
        Map<Hex, Integer> reachable = state == null
                ? PathFinder.getReachableHexes(gameMap, unit)
                : PathFinder.getReachableHexes(state, unit);
        Integer totalCost = reachable.get(target);
        if (totalCost != null && totalCost > 0) {
            return MovementAvailability.available(totalCost,
                    "Move to " + target.getTerrainType().getDisplayName() + " for " + totalCost + " Action Point"
                            + (totalCost == 1 ? "." : "s."));
        }
        if (HexUtils.getNeighbors(unit.getCurrentHex().getRow(), unit.getCurrentHex().getCol(),
                gameMap.getGrid()).contains(target)) {
            int terrainCost = target.getTerrainType().getMovementCost();
            int edgeCost = gameMap.getMovementCost(unit.getCurrentHex(), target);
            int seasonPenalty = state == null ? 0
                    : state.getClimateState().getSeason().movementPenalty(target.getTerrainType());
            int requiredActionPoints = edgeCost + seasonPenalty;
            String modifiers = movementModifiers(terrainCost, edgeCost, seasonPenalty);
            return MovementAvailability.unavailable(target.getTerrainType().getDisplayName() + " needs "
                    + requiredActionPoints + " Action Points" + modifiers + ", but this unit has "
                    + unit.getActionPoints() + ".");
        }
        return MovementAvailability.unavailable(
                "This destination is outside the unit's current Action Point range. Use a highlighted hex.");
    }

    private String movementModifiers(int terrainCost, int edgeCost, int seasonPenalty) {
        StringBuilder result = new StringBuilder(" (terrain " + terrainCost);
        if (edgeCost > terrainCost) result.append(", river +").append(edgeCost - terrainCost);
        if (seasonPenalty > 0) result.append(", season +").append(seasonPenalty);
        return result.append(')').toString();
    }
}
