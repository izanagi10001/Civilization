package server.game;

import model.climate.MapPosition;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.movement.TerrainTraversalRules;
import model.technology.TechnologyType;
import model.units.Explorer;
import model.units.Unit;
import model.units.UnitDomain;
import model.units.Worker;
import server.validation.ActionValidationCode;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

public final class ServerMovementService {
    public MoveEvaluation evaluate(
            AuthoritativeMatchState match,
            OwnerId playerId,
            Unit unit,
            int destinationRow,
            int destinationColumn
    ) {
        Objects.requireNonNull(match, "match");
        MatchPlayer player = match.requirePlayer(playerId);
        if (unit == null || !unit.isAlive() || unit.getCurrentHex() == null) {
            return rejected(ActionValidationCode.ENTITY_NOT_FOUND, "The selected unit is unavailable.");
        }
        if (!unit.isOwnedBy(playerId)) {
            return rejected(ActionValidationCode.NOT_OWNER,
                    "The selected unit does not belong to the authenticated player.");
        }
        Hex destination = match.gameMap().getHex(destinationRow, destinationColumn);
        if (destination == null) {
            return rejected(ActionValidationCode.INVALID_ARGUMENT, "Destination is outside the game map.");
        }
        if (destination == unit.getCurrentHex()) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED, "The unit is already on this hex.");
        }
        if (unit instanceof Worker worker && worker.isWorking()) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Release this Worker from its facility before moving.");
        }
        GameState playerState = player.gameState();
        if (playerState.getClimateState().isTerrainBlocked(
                new MapPosition(destinationRow, destinationColumn), playerState.getCurrentTurn())) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "This hex is temporarily blocked by a natural disaster.");
        }
        if (!(unit instanceof Explorer)
                && !player.hasExplored(new MapPosition(destinationRow, destinationColumn))) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Only an Explorer can enter an unexplored hex.");
        }
        boolean sailing = playerState.getPlayerTownHall().getTechnologyManager()
                .isUnlocked(TechnologyType.SAILING);
        if (!TerrainTraversalRules.canEnter(unit, destination, sailing)) {
            String message = destination.getTerrainType() == TerrainType.SEA
                    ? "Research Sailing before entering Sea."
                    : destination.getTerrainType().getDisplayName() + " is impassable.";
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED, message);
        }
        if (!destination.canAcceptUnit(unit)) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "This hex is occupied by an enemy or has reached its stack limit.");
        }
        Integer cost = reachableCosts(match, player, unit, sailing).get(destination);
        if (cost == null || cost < 1) {
            return rejected(ActionValidationCode.INSUFFICIENT_ACTION_POINTS,
                    "Destination is outside this unit's current Action Point range.");
        }
        return MoveEvaluation.allowed(cost);
    }

    public boolean move(
            AuthoritativeMatchState match,
            Unit unit,
            int destinationRow,
            int destinationColumn,
            int actionPointCost
    ) {
        Hex destination = match.gameMap().getHex(destinationRow, destinationColumn);
        boolean enteringSea = unit.getDomain() == UnitDomain.LAND
                && unit.getCurrentHex().getTerrainType() != TerrainType.SEA
                && destination.getTerrainType() == TerrainType.SEA;
        if (!unit.move(destination, actionPointCost, match.gameMap().getGrid(), false)) return false;
        if (enteringSea) unit.decreaseActionPoints(unit.getActionPoints());
        match.refreshExploration();
        return true;
    }

    private Map<Hex, Integer> reachableCosts(
            AuthoritativeMatchState match,
            MatchPlayer player,
            Unit unit,
            boolean sailing
    ) {
        GameMap map = match.gameMap();
        Map<Hex, Integer> costs = new HashMap<>();
        PriorityQueue<Node> frontier = new PriorityQueue<>(Comparator.comparingInt(Node::cost));
        Hex origin = unit.getCurrentHex();
        costs.put(origin, 0);
        frontier.add(new Node(origin, 0));
        while (!frontier.isEmpty()) {
            Node current = frontier.poll();
            if (current.cost() > costs.getOrDefault(current.hex(), Integer.MAX_VALUE)) continue;
            if (unit.getDomain() == UnitDomain.LAND
                    && origin.getTerrainType() != TerrainType.SEA
                    && current.hex().getTerrainType() == TerrainType.SEA) continue;
            for (Hex neighbor : HexUtils.getNeighbors(
                    current.hex().getRow(), current.hex().getCol(), map.getGrid())) {
                if (!(unit instanceof Explorer)
                        && !player.hasExplored(new MapPosition(neighbor.getRow(), neighbor.getCol()))) continue;
                if (!TerrainTraversalRules.canEnter(unit, neighbor, sailing)) continue;
                if (neighbor != origin && !neighbor.canAcceptUnit(unit)) continue;
                if (player.gameState().getClimateState().isTerrainBlocked(
                        new MapPosition(neighbor.getRow(), neighbor.getCol()),
                        player.gameState().getCurrentTurn())) continue;
                int nextCost = current.cost() + map.getMovementCost(current.hex(), neighbor)
                        + player.gameState().getClimateState().getSeason()
                        .movementPenalty(neighbor.getTerrainType());
                if (nextCost <= unit.getActionPoints()
                        && nextCost < costs.getOrDefault(neighbor, Integer.MAX_VALUE)) {
                    costs.put(neighbor, nextCost);
                    frontier.add(new Node(neighbor, nextCost));
                }
            }
        }
        return costs;
    }

    private static MoveEvaluation rejected(ActionValidationCode code, String message) {
        return MoveEvaluation.rejected(code, message);
    }

    private record Node(Hex hex, int cost) {
    }
}
