package model.disaster;

import model.buildings.Building;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TsunamiDisaster implements NaturalDisasterStrategy {
    public static final int UNIT_DAMAGE = 30;

    @Override
    public boolean canOccur(GameState state, int turn) {
        return state != null && !eligibleCenters(state).isEmpty();
    }

    @Override
    public Optional<DisasterEvent> trigger(GameState state, int turn) {
        List<Hex> centers = eligibleCenters(state);
        if (centers.isEmpty()) return Optional.empty();
        return Optional.of(triggerAt(state, turn,
                centers.get(state.getRandomSource().nextInt(centers.size()))));
    }

    public DisasterEvent triggerAt(GameState state, int turn, Hex center) {
        if (center == null || center.getTerrainType() != TerrainType.COAST) {
            throw new IllegalArgumentException("A tsunami must start on Coast");
        }
        List<Hex> neighbors = coastNeighbors(state, center);
        if (neighbors.size() < 2) throw new IllegalArgumentException("A tsunami needs two adjacent Coast hexes");
        int firstIndex = state.getRandomSource().nextInt(neighbors.size());
        List<Hex> affected = new ArrayList<>();
        affected.add(center);
        affected.add(neighbors.get(firstIndex));
        affected.add(neighbors.get((firstIndex + 1) % neighbors.size()));
        for (Hex hex : affected) {
            hex.getUnits().forEach(unit -> unit.applyDamage(UNIT_DAMAGE));
            Building building = hex.getBuilding();
            if (building != null) building.destroy();
        }
        state.purgeDeadUnits();
        return new DisasterEvent(turn, DisasterType.TSUNAMI,
                new MapPosition(center.getRow(), center.getCol()), DisasterSupport.positions(affected),
                DisasterSupport.isVisible(affected));
    }

    private List<Hex> eligibleCenters(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.COAST)
                .filter(hex -> coastNeighbors(state, hex).size() >= 2)
                .toList();
    }

    private List<Hex> coastNeighbors(GameState state, Hex center) {
        return HexUtils.getNeighbors(center.getRow(), center.getCol(), state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.COAST)
                .toList();
    }
}
