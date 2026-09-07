package model.disaster;

import model.buildings.Building;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.units.Unit;

import java.util.List;
import java.util.Optional;

public final class TornadoDisaster implements NaturalDisasterStrategy {
    public static final int PATH_LENGTH = 4;
    public static final int UNIT_DAMAGE = 30;
    public static final int BUILDING_DAMAGE = 40;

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
        if (center == null || !isTornadoTerrain(center)) return Optional.empty();
        Optional<List<Hex>> generated = DisasterPath.create(state, center, PATH_LENGTH - 1,
                this::canTraverse);
        if (generated.isEmpty()) return Optional.empty();
        List<Hex> path = generated.get();
        for (Hex hex : path) {
            for (Unit unit : hex.getUnits()) {
                unit.applyDamage(UNIT_DAMAGE);
                if (unit.isAlive()) throwUnit(state, unit, path);
            }
            Building building = hex.getBuilding();
            if (building != null) building.applySiegeDamage(BUILDING_DAMAGE);
            hex.getRoad().ifPresent(road -> road.destroy());
        }
        state.purgeDeadUnits();
        List<MapPosition> positions = DisasterSupport.positions(path);
        return Optional.of(new DisasterEvent(turn, DisasterType.TORNADO,
                new MapPosition(center.getRow(), center.getCol()), positions, positions,
                DisasterSupport.isVisible(path)));
    }

    private void throwUnit(GameState state, Unit unit, List<Hex> path) {
        Hex origin = unit.getCurrentHex();
        List<Hex> destinations = HexUtils.getNeighbors(origin.getRow(), origin.getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(this::canTraverse)
                .filter(hex -> !path.contains(hex))
                .filter(hex -> !hex.hasUnits())
                .filter(hex -> !state.getClimateState().isTerrainBlocked(
                        new MapPosition(hex.getRow(), hex.getCol()), state.getCurrentTurn()))
                .toList();
        if (!destinations.isEmpty()) {
            unit.relocateByHazard(destinations.get(state.getRandomSource().nextInt(destinations.size())));
        }
    }

    private List<Hex> eligibleCenters(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(this::isTornadoTerrain)
                .filter(hex -> DisasterPath.exists(state, hex, PATH_LENGTH - 1, this::canTraverse))
                .toList();
    }

    private boolean isTornadoTerrain(Hex hex) {
        return hex.getTerrainType() == TerrainType.PLAINS
                || hex.getTerrainType() == TerrainType.GRASSLAND;
    }

    private boolean canTraverse(Hex hex) {
        TerrainType terrain = hex.getTerrainType();
        return terrain != TerrainType.SEA && terrain != TerrainType.MOUNTAIN
                && terrain != TerrainType.MOUNTAIN_RANGE && terrain != TerrainType.VOLCANO;
    }
}
