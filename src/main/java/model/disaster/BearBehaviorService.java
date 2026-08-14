package model.disaster;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.units.Bear;
import model.units.MilitaryUnit;
import model.units.Unit;

import java.util.Comparator;
import java.util.List;

public final class BearBehaviorService {
    public void process(GameState state) {
        for (Bear bear : state.getActiveUnits().stream().filter(Bear.class::isInstance)
                .map(Bear.class::cast).toList()) {
            if (!bear.isAlive()) continue;
            bear.resetActionPoints();
            Unit target = chooseTarget(state, bear);
            if (target == null) {
                state.removeUnit(bear);
                continue;
            }
            if (HexUtils.distance(state.getGameMap(), bear.getCurrentHex(), target.getCurrentHex()) > 1) {
                moveOneStep(state, bear, target.getCurrentHex());
            }
            if (bear.isAlive() && target.isAlive()
                    && HexUtils.distance(state.getGameMap(), bear.getCurrentHex(), target.getCurrentHex()) == 1
                    && bear.consumeAttackAction()) {
                target.applyDamage(Bear.ATTACK_DAMAGE);
            }
        }
        state.purgeDeadUnits();
    }

    private Unit chooseTarget(GameState state, Bear bear) {
        return state.getPlayerUnits().stream()
                .filter(Unit::isAlive)
                .filter(unit -> HexUtils.distance(state.getGameMap(), bear.getDenHex(), unit.getCurrentHex()) <= 3)
                .min(Comparator.comparingInt((Unit unit) -> unit instanceof MilitaryUnit ? 1 : 0)
                        .thenComparingInt(unit -> HexUtils.distance(
                                state.getGameMap(), bear.getCurrentHex(), unit.getCurrentHex())))
                .orElse(null);
    }

    private void moveOneStep(GameState state, Bear bear, Hex target) {
        List<Hex> candidates = HexUtils.getNeighbors(bear.getCurrentHex().getRow(), bear.getCurrentHex().getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() != TerrainType.SEA)
                .filter(hex -> hex.getTerrainType() != TerrainType.MOUNTAIN_RANGE)
                .filter(hex -> hex.canAcceptUnit(bear))
                .sorted(Comparator.comparingInt(hex -> HexUtils.distance(state.getGameMap(), hex, target)))
                .toList();
        if (candidates.isEmpty()) return;
        Hex next = candidates.get(0);
        int cost = Math.min(bear.getActionPoints(), Math.max(1,
                state.getGameMap().getMovementCost(bear.getCurrentHex(), next)));
        bear.move(next, cost, state.getGameMap().getGrid());
    }
}
