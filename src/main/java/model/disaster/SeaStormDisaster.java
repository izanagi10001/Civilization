package model.disaster;

import model.buildings.Building;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.units.UnitDomain;

import java.util.List;
import java.util.Optional;

public final class SeaStormDisaster implements NaturalDisasterStrategy {
    public static final int RADIUS = 2;
    public static final int SHIP_DAMAGE = 40;
    public static final int COASTAL_BUILDING_DAMAGE = 30;
    public static final int COASTAL_LAND_UNIT_DAMAGE = 20;

    @Override
    public boolean canOccur(GameState state, int turn) {
        return state != null && state.getGameMap().getAllHexes().stream()
                .anyMatch(hex -> hex.getTerrainType() == TerrainType.SEA);
    }

    @Override
    public Optional<DisasterEvent> trigger(GameState state, int turn) {
        List<Hex> centers = state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA)
                .toList();
        if (centers.isEmpty()) return Optional.empty();
        return Optional.of(triggerAt(state, turn,
                centers.get(state.getRandomSource().nextInt(centers.size()))));
    }

    public DisasterEvent triggerAt(GameState state, int turn, Hex center) {
        if (center == null || center.getTerrainType() != TerrainType.SEA) {
            throw new IllegalArgumentException("A sea storm must start on Sea");
        }
        List<Hex> affected = HexUtils.getHexesInRadius(center.getRow(), center.getCol(), RADIUS,
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.SEA
                        || hex.getTerrainType() == TerrainType.COAST)
                .toList();
        for (Hex hex : affected) {
            hex.getUnits().forEach(unit -> {
                if (unit.getDomain() == UnitDomain.NAVAL) {
                    unit.applyDamage(SHIP_DAMAGE);
                    unit.decreaseActionPoints(unit.getActionPoints());
                } else if (hex.getTerrainType() == TerrainType.COAST) {
                    unit.applyDamage(COASTAL_LAND_UNIT_DAMAGE);
                }
            });
            Building building = hex.getBuilding();
            if (building != null) building.applySiegeDamage(COASTAL_BUILDING_DAMAGE);
        }
        state.purgeDeadUnits();
        return new DisasterEvent(turn, DisasterType.SEA_STORM,
                new MapPosition(center.getRow(), center.getCol()), DisasterSupport.positions(affected),
                DisasterSupport.isVisible(affected));
    }
}
