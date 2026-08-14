package model.tribe.behavior;

import model.combat.CombatResolver;
import model.combat.CombatResult;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.tribe.Tribe;
import model.tribe.relation.TribeRelationStatus;
import model.units.Builder;
import model.units.MilitaryUnit;
import model.units.Unit;
import model.units.Worker;

import java.io.Serial;
import java.util.Comparator;
import java.util.List;

public final class AggressiveTribeBehaviorStrategy extends DefensiveTribeBehaviorStrategy {
    @Serial
    private static final long serialVersionUID = 1L;

    @Override
    public TribeTurnAction execute(Tribe tribe, GameState state, int endingTurn) {
        if (tribe.getRelationStatus() != TribeRelationStatus.ENEMY || tribe.isDefeated()) {
            return super.execute(tribe, state, endingTurn);
        }
        List<Unit> targets = state.getPlayerUnits().stream()
                .filter(unit -> HexUtils.distance(state.getGameMap(), tribe.getCampHex(), unit.getCurrentHex()) <= 5)
                .sorted(Comparator.comparingInt(this::targetPriority)
                        .thenComparingInt(unit -> HexUtils.distance(state.getGameMap(), tribe.getCampHex(),
                                unit.getCurrentHex())))
                .toList();
        if (targets.isEmpty()) return super.execute(tribe, state, endingTurn);
        for (MilitaryUnit guardian : state.getUnitsOwnedBy(tribe.getOwnerId()).stream()
                .filter(MilitaryUnit.class::isInstance).map(MilitaryUnit.class::cast).toList()) {
            guardian.resetActionPoints();
            Unit target = targets.get(0);
            TribeTurnAction action = pursueAndAttack(tribe, guardian, target, state, endingTurn);
            if (action != TribeTurnAction.NONE) return action;
        }
        return super.execute(tribe, state, endingTurn);
    }

    private TribeTurnAction pursueAndAttack(Tribe tribe, MilitaryUnit guardian, Unit target,
                                            GameState state, int endingTurn) {
        int distance = HexUtils.distance(state.getGameMap(), guardian.getCurrentHex(), target.getCurrentHex());
        if (guardian.canAttackAtDistance(distance)) return attack(tribe, guardian, target, state, endingTurn);
        Hex next = HexUtils.getNeighbors(guardian.getCurrentHex().getRow(), guardian.getCurrentHex().getCol(),
                        state.getGameMap().getGrid()).stream()
                .filter(hex -> hex.getTerrainType() != TerrainType.MOUNTAIN)
                .filter(hex -> hex.canAcceptUnit(guardian))
                .filter(hex -> state.getGameMap().getMovementCost(guardian.getCurrentHex(), hex)
                        <= guardian.getActionPoints())
                .min(Comparator.comparingInt(hex -> HexUtils.distance(state.getGameMap(), hex,
                        target.getCurrentHex())))
                .orElse(null);
        if (next == null || HexUtils.distance(state.getGameMap(), next, target.getCurrentHex()) >= distance) {
            return TribeTurnAction.NONE;
        }
        int movementCost = state.getGameMap().getMovementCost(guardian.getCurrentHex(), next);
        if (!guardian.move(next, movementCost, state.getGameMap().getGrid())) return TribeTurnAction.NONE;
        distance = HexUtils.distance(state.getGameMap(), guardian.getCurrentHex(), target.getCurrentHex());
        if (guardian.canAttackAtDistance(distance)) return attack(tribe, guardian, target, state, endingTurn);
        return TribeTurnAction.UNIT_MOVED;
    }

    private TribeTurnAction attack(Tribe tribe, MilitaryUnit guardian, Unit target,
                                   GameState state, int endingTurn) {
        CombatResult result = new CombatResolver(state).attackUnitsFor(
                tribe.getOwnerId(), guardian.getCurrentHex(), target.getCurrentHex());
        if (!result.successful()) return TribeTurnAction.NONE;
        state.getNotificationCenter().publish(new GameNotification(endingTurn, NotificationType.TRIBE_ATTACK,
                tribe.getName() + " attacked player units."));
        return TribeTurnAction.PLAYER_ATTACKED;
    }

    private int targetPriority(Unit unit) {
        if (unit instanceof MilitaryUnit) return 1;
        if (unit instanceof Builder || unit instanceof Worker) return 2;
        return 3;
    }
}
