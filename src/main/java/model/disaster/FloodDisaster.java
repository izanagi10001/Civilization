package model.disaster;

import model.buildings.Building;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.climate.Season;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

import java.util.List;
import java.util.Optional;

public final class FloodDisaster implements NaturalDisasterStrategy {
    @Override
    public boolean canOccur(GameState state, int turn) {
        return state != null && state.getClimateState().getSeason() == Season.AUTUMN
                && !eligibleCenters(state).isEmpty();
    }

    @Override
    public Optional<DisasterEvent> trigger(GameState state, int turn) {
        List<Hex> candidates = eligibleCenters(state);
        if (candidates.isEmpty()) return Optional.empty();
        return Optional.of(triggerAt(state, turn,
                candidates.get(state.getRandomSource().nextInt(candidates.size()))));
    }

    public DisasterEvent triggerAt(GameState state, int turn, Hex center) {
        List<Hex> affected = HexUtils.getHexesInRadius(center.getRow(), center.getCol(), 1,
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() != TerrainType.SEA)
                .filter(hex -> hex.getTerrainType() != TerrainType.MOUNTAIN)
                .filter(hex -> hex.getTerrainType() != TerrainType.MOUNTAIN_RANGE)
                .filter(hex -> hex.getTerrainType() != TerrainType.VOLCANO)
                .toList();
        for (Hex hex : affected) {
            hex.getUnits().forEach(unit -> {
                unit.applyDamage(20);
                unit.decreaseActionPoints(unit.getActionPoints());
            });
            Building building = hex.getBuilding();
            if (building != null) {
                building.applySiegeDamage(30);
                if (building.isActive()) building.disableThroughTurn(turn + 1);
            }
            hex.getRoad().ifPresent(road -> {
                if (road.isActive()) road.destroy();
            });
        }
        state.getGameMap().getEdges().stream()
                .filter(edge -> affected.contains(edge.getFirstHex()) || affected.contains(edge.getSecondHex()))
                .flatMap(edge -> edge.getWall().stream())
                .distinct()
                .forEach(wall -> wall.applySiegeDamage(30));
        state.purgeDeadUnits();
        return new DisasterEvent(turn, DisasterType.FLOOD,
                new MapPosition(center.getRow(), center.getCol()), DisasterSupport.positions(affected),
                DisasterSupport.isVisible(affected));
    }

    private List<Hex> eligibleCenters(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.PLAINS
                        || hex.getTerrainType() == TerrainType.GRASSLAND
                        || hex.getTerrainType() == TerrainType.FOREST)
                .filter(hex -> HexUtils.getNeighbors(hex.getRow(), hex.getCol(), state.getGameMap().getGrid()).stream()
                        .anyMatch(neighbor -> neighbor.getTerrainType() == TerrainType.COAST
                                || state.getGameMap().getEdge(hex, neighbor)
                                .map(edge -> edge.hasRiver()).orElse(false)))
                .toList();
    }
}
