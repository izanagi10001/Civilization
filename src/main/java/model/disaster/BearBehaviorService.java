package model.disaster;

import model.game.GameState;
import model.combat.CombatDiceRoller;
import model.combat.RandomCombatDiceRoller;
import model.combat.WildlifeCombatResolver;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.units.Bear;
import model.units.MilitaryUnit;
import model.units.Unit;
import model.climate.MapPosition;

import java.util.Comparator;
import java.util.List;

public final class BearBehaviorService {
    public void process(GameState state) {
        process(state, new RandomCombatDiceRoller(state.getRandomSource()));
    }

    public void process(GameState state, CombatDiceRoller diceRoller) {
        WildlifeCombatResolver combat = new WildlifeCombatResolver(diceRoller);
        for (Bear bear : state.getActiveUnits().stream().filter(Bear.class::isInstance)
                .map(Bear.class::cast).toList()) {
            if (!bear.isReadyToAct(state.getCurrentTurn())) continue;
            if (!bear.beginTurn(state.getCurrentTurn())) continue;
            Unit target = chooseTarget(state, bear);
            if (target == null) {
                state.removeUnit(bear);
                continue;
            }
            while (HexUtils.distance(state.getGameMap(), bear.getCurrentHex(), target.getCurrentHex()) > 1) {
                if (!moveOneStep(state, bear, target.getCurrentHex())) break;
            }
            combat.resolve(state, bear, target);
        }
        state.purgeDeadUnits();
    }

    private Unit chooseTarget(GameState state, Bear bear) {
        return state.getPlayerUnits().stream()
                .filter(Unit::isAlive)
                .filter(unit -> unit.getCurrentHex() != null)
                .filter(unit -> HexUtils.distance(state.getGameMap(), bear.getDenHex(), unit.getCurrentHex()) <= 3)
                .min(Comparator.comparingInt((Unit unit) -> unit instanceof MilitaryUnit ? 1 : 0)
                        .thenComparingInt(unit -> HexUtils.distance(
                                state.getGameMap(), bear.getCurrentHex(), unit.getCurrentHex())))
                .orElse(null);
    }

    private boolean moveOneStep(GameState state, Bear bear, Hex target) {
        List<Hex> candidates = HexUtils.getNeighbors(bear.getCurrentHex().getRow(), bear.getCurrentHex().getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() != TerrainType.SEA)
                .filter(hex -> !hex.getTerrainType().isImpassable())
                .filter(hex -> !state.getClimateState().isTerrainBlocked(
                        new MapPosition(hex.getRow(), hex.getCol()), state.getCurrentTurn()))
                .filter(hex -> hex.canAcceptUnit(bear))
                .filter(hex -> HexUtils.distance(state.getGameMap(), bear.getDenHex(), hex) <= 3)
                .filter(hex -> HexUtils.distance(state.getGameMap(), hex, target)
                        < HexUtils.distance(state.getGameMap(), bear.getCurrentHex(), target))
                .filter(hex -> movementCost(state, bear, hex) <= bear.getActionPoints())
                .sorted(Comparator.comparingInt(hex -> HexUtils.distance(state.getGameMap(), hex, target)))
                .toList();
        if (candidates.isEmpty()) return false;
        Hex next = candidates.get(0);
        return bear.move(next, movementCost(state, bear, next), state.getGameMap().getGrid(), false);
    }

    private int movementCost(GameState state, Bear bear, Hex destination) {
        long cost = (long) state.getGameMap().getMovementCost(bear.getCurrentHex(), destination)
                + state.getClimateState().getSeason().movementPenalty(destination.getTerrainType());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, cost));
    }
}
