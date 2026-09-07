package model.disaster;

import model.buildings.Building;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.game.GameState;
import model.map.Hex;
import model.map.TerrainType;

import java.util.List;
import java.util.Optional;

public final class AvalancheDisaster implements NaturalDisasterStrategy {
    public static final int DOWNHILL_PATH_LENGTH = 3;
    public static final int UNIT_DAMAGE = 40;
    public static final int STRUCTURE_DAMAGE = 50;
    public static final int BLOCKED_TURNS = 1;

    @Override
    public boolean canOccur(GameState state, int turn) {
        return state != null && !eligibleCenters(state).isEmpty();
    }

    @Override
    public Optional<DisasterEvent> trigger(GameState state, int turn) {
        List<Hex> centers = eligibleCenters(state);
        if (centers.isEmpty()) return Optional.empty();
        return triggerAt(state, turn, centers.get(state.getRandomSource().nextInt(centers.size())));
    }

    public Optional<DisasterEvent> triggerAt(GameState state, int turn, Hex center) {
        if (center == null || !isMountain(center)) return Optional.empty();
        Optional<List<Hex>> generated = DisasterPath.create(state, center, DOWNHILL_PATH_LENGTH,
                this::isDownhillLand);
        if (generated.isEmpty()) return Optional.empty();
        List<Hex> path = generated.get();
        for (Hex hex : path) {
            hex.getUnits().forEach(unit -> unit.applyDamage(UNIT_DAMAGE));
            Building building = hex.getBuilding();
            if (building != null) building.applySiegeDamage(STRUCTURE_DAMAGE);
            hex.getRoad().ifPresent(road -> road.destroy());
        }
        state.purgeDeadUnits();
        List<MapPosition> positions = DisasterSupport.positions(path);
        state.getClimateState().blockTerrain(positions, DisasterType.AVALANCHE, turn + BLOCKED_TURNS);
        return Optional.of(new DisasterEvent(turn, DisasterType.AVALANCHE,
                new MapPosition(center.getRow(), center.getCol()), positions, positions,
                DisasterSupport.isVisible(path)));
    }

    private List<Hex> eligibleCenters(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(this::isMountain)
                .filter(hex -> DisasterPath.exists(state, hex, DOWNHILL_PATH_LENGTH, this::isDownhillLand))
                .toList();
    }

    private boolean isMountain(Hex hex) {
        return hex.getTerrainType() == TerrainType.MOUNTAIN
                || hex.getTerrainType() == TerrainType.MOUNTAIN_RANGE;
    }

    private boolean isDownhillLand(Hex hex) {
        return hex.getTerrainType() != TerrainType.SEA
                && hex.getTerrainType() != TerrainType.VOLCANO;
    }
}
