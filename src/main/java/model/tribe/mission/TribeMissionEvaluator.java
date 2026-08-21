package model.tribe.mission;

import model.buildings.Dock;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.tribe.Tribe;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class TribeMissionEvaluator {
    public boolean evaluateAutomaticObjective(GameState state, Tribe tribe, TribeMission mission) {
        return isAutomaticObjectiveSatisfied(state, tribe, mission) && mission.markReady();
    }

    public boolean isAutomaticObjectiveSatisfied(GameState state, Tribe tribe, TribeMission mission) {
        if (state == null || tribe == null || mission == null || mission.getStatus() != MissionStatus.ACTIVE) {
            return false;
        }
        return switch (mission.getType()) {
            case TRADE_ROUTE_CONNECTION -> hasRoadConnection(state, tribe);
            case COASTAL_DEVELOPMENT -> hasNearbyDock(state, tribe);
            case MILITARY_AID -> mission.getProgress() >= mission.getType().getRequiredProgress();
            case FOOD_STORAGE_SUPPORT, MINING_TOOLS -> false;
        };
    }

    public boolean hasRoadConnection(GameState state, Tribe tribe) {
        Set<Hex> destinations = new HashSet<>(HexUtils.getNeighbors(
                tribe.getCampHex().getRow(), tribe.getCampHex().getCol(), state.getGameMap().getGrid()));
        ArrayDeque<Hex> frontier = new ArrayDeque<>();
        Set<Hex> visited = new HashSet<>();
        for (Hex hex : state.getGameMap().getAllHexes()) {
            if (hex.getBuilding() != null && state.isPlayerOwned(hex.getBuilding()) && hex.hasRoad()) {
                frontier.add(hex);
                visited.add(hex);
            }
        }
        while (!frontier.isEmpty()) {
            Hex current = frontier.removeFirst();
            if (destinations.contains(current)) return true;
            for (Hex neighbor : HexUtils.getNeighbors(current.getRow(), current.getCol(), state.getGameMap().getGrid())) {
                if (neighbor.hasRoad() && visited.add(neighbor)) frontier.addLast(neighbor);
            }
        }
        return false;
    }

    public boolean hasNearbyDock(GameState state, Tribe tribe) {
        return state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getBuilding() instanceof Dock)
                .filter(hex -> state.isPlayerOwned(hex.getBuilding()))
                .anyMatch(hex -> HexUtils.distance(state.getGameMap(), tribe.getCampHex(), hex) <= 4);
    }
}
