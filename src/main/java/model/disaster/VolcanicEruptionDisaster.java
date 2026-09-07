package model.disaster;

import model.buildings.Building;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;

import java.util.List;
import java.util.Optional;

public final class VolcanicEruptionDisaster implements NaturalDisasterStrategy {
    public static final int LAVA_PATH_LENGTH = 3;
    public static final int LAVA_DAMAGE = 60;
    public static final int ADJACENT_DAMAGE = 30;
    public static final int BLOCKED_TURNS = 3;

    @Override
    public boolean canOccur(GameState state, int turn) {
        return state != null && !eligibleCenters(state).isEmpty();
    }

    @Override
    public Optional<DisasterEvent> trigger(GameState state, int turn) {
        List<Hex> centers = eligibleCenters(state);
        if (centers.isEmpty()) return Optional.empty();
        Hex center = centers.get(state.getRandomSource().nextInt(centers.size()));
        return triggerAt(state, turn, center);
    }

    public Optional<DisasterEvent> triggerAt(GameState state, int turn, Hex center) {
        if (center == null || center.getTerrainType() != TerrainType.VOLCANO) return Optional.empty();
        Optional<List<Hex>> generated = DisasterPath.create(state, center, LAVA_PATH_LENGTH,
                this::canCarryLava);
        if (generated.isEmpty()) return Optional.empty();
        List<Hex> lavaPath = generated.get().subList(1, generated.get().size());
        List<Hex> neighbors = HexUtils.getNeighbors(center.getRow(), center.getCol(),
                state.getGameMap().getGrid());
        List<Hex> affected = DisasterSupport.distinct(List.of(center), neighbors, lavaPath);

        center.getUnits().forEach(unit -> unit.consume());
        for (Hex hex : lavaPath) {
            hex.getUnits().forEach(unit -> unit.applyDamage(LAVA_DAMAGE));
            Building building = hex.getBuilding();
            if (building != null) building.destroy();
            hex.getRoad().ifPresent(road -> road.destroy());
        }
        for (Hex hex : neighbors) {
            if (!lavaPath.contains(hex)) hex.getUnits().forEach(unit -> unit.applyDamage(ADJACENT_DAMAGE));
        }
        state.purgeDeadUnits();
        List<MapPosition> blocked = DisasterSupport.positions(lavaPath);
        state.getClimateState().blockTerrain(blocked, DisasterType.VOLCANIC_ERUPTION, turn + BLOCKED_TURNS);
        return Optional.of(new DisasterEvent(turn, DisasterType.VOLCANIC_ERUPTION,
                new MapPosition(center.getRow(), center.getCol()), DisasterSupport.positions(affected),
                blocked, DisasterSupport.isVisible(affected)));
    }

    private List<Hex> eligibleCenters(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.VOLCANO)
                .filter(hex -> DisasterPath.exists(state, hex, LAVA_PATH_LENGTH, this::canCarryLava))
                .toList();
    }

    private boolean canCarryLava(Hex hex) {
        TerrainType terrain = hex.getTerrainType();
        return terrain != TerrainType.SEA && terrain != TerrainType.MOUNTAIN
                && terrain != TerrainType.MOUNTAIN_RANGE && terrain != TerrainType.VOLCANO;
    }
}
