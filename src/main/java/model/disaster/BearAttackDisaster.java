package model.disaster;

import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.units.Bear;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class BearAttackDisaster implements NaturalDisasterStrategy {
    public static final int MINIMUM_TURN = 10;

    @Override
    public boolean canOccur(GameState state, int turn) {
        return state != null && turn >= MINIMUM_TURN
                && state.getClimateState().bearAttackIsOffCooldown(turn)
                && !eligibleDens(state).isEmpty();
    }

    @Override
    public Optional<DisasterEvent> trigger(GameState state, int turn) {
        if (!canOccur(state, turn)) return Optional.empty();
        List<Hex> dens = eligibleDens(state);
        if (dens.isEmpty()) return Optional.empty();
        Hex den = dens.get(state.getRandomSource().nextInt(dens.size()));
        List<Hex> nearbyUnits = HexUtils.getHexesInRadius(den.getRow(), den.getCol(), 3,
                        state.getGameMap().getGrid()).stream()
                .filter(Hex::hasUnits)
                .filter(hex -> hex.getUnits().stream().anyMatch(state::isPlayerOwned))
                .toList();
        int bearCount = nearbyUnits.stream().mapToInt(hex -> (int) hex.getUnits().stream()
                .filter(state::isPlayerOwned).count()).sum() >= 3 ? 2 : 1;
        List<Hex> spawnHexes = new ArrayList<>();
        spawnHexes.add(den);
        if (bearCount == 2) {
            Hex second = HexUtils.getHexesInRadius(den.getRow(), den.getCol(), 3, state.getGameMap().getGrid())
                    .stream()
                    .filter(hex -> hex != den && !hex.hasUnits() && hex.getTerrainType() == TerrainType.FOREST)
                    .min(Comparator.comparingInt(hex -> HexUtils.distance(state.getGameMap(), den, hex)))
                    .orElse(den);
            spawnHexes.add(second);
        }
        for (Hex spawnHex : spawnHexes) {
            Bear bear = new Bear(state.getClimateState().getWildlifeOwnerId(), den, spawnHex, turn);
            state.addUnit(bear);
        }
        List<Hex> affected = HexUtils.getHexesInRadius(den.getRow(), den.getCol(), 3,
                state.getGameMap().getGrid());
        return Optional.of(new DisasterEvent(turn, DisasterType.BEAR_ATTACK,
                new MapPosition(den.getRow(), den.getCol()), DisasterSupport.positions(affected),
                DisasterSupport.isVisible(affected)));
    }

    private List<Hex> eligibleDens(GameState state) {
        return state.getGameMap().getAllHexes().stream()
                .filter(hex -> hex.getTerrainType() == TerrainType.FOREST && !hex.hasUnits())
                .filter(hex -> HexUtils.getHexesInRadius(hex.getRow(), hex.getCol(), 3,
                                state.getGameMap().getGrid()).stream()
                        .flatMap(candidate -> candidate.getUnits().stream())
                        .anyMatch(state::isPlayerOwned))
                .toList();
    }
}
