package server.combat;

import model.combat.CombatDiceComparison;
import model.combat.CombatDieRoll;
import model.combat.CombatDiceRoller;
import model.combat.CombatResult;
import model.combat.CombatSide;
import model.combat.CombatStructure;
import model.combat.CombatTargetType;
import model.combat.RandomCombatDiceRoller;
import model.combat.damage.DamageReport;
import model.combat.damage.MilitaryDamageChain;
import model.entity.EntityId;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.map.Wall;
import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;
import model.units.Unit;
import model.item.ConsumableItemType;
import server.game.AuthoritativeMatchState;
import server.validation.ActionRejection;
import server.validation.ActionValidationCode;
import server.validation.AuthenticatedAction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class ServerPvpCombatService {
    private final Function<GameState, CombatDiceRoller> diceFactory;
    private final MilitaryDamageChain damageChain;

    public ServerPvpCombatService() {
        this(state -> new RandomCombatDiceRoller(state.getRandomSource()), new MilitaryDamageChain());
    }

    public ServerPvpCombatService(
            Function<GameState, CombatDiceRoller> diceFactory,
            MilitaryDamageChain damageChain
    ) {
        this.diceFactory = Objects.requireNonNull(diceFactory, "diceFactory");
        this.damageChain = Objects.requireNonNull(damageChain, "damageChain");
    }

    public PvpCombatEvaluation evaluate(AuthoritativeMatchState state, AuthenticatedAction action) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(action, "action");
        Unit selected = state.findUnit(action.argument("attackerUnitId").orElse("")).orElse(null);
        if (!(selected instanceof MilitaryUnit military) || !military.isAlive()
                || military.getCurrentHex() == null) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "The selected unit is not an active military attacker.");
        }
        if (!military.isOwnedBy(action.playerId())) {
            return rejected(ActionValidationCode.NOT_OWNER,
                    "The selected military unit is not owned by the authenticated player.");
        }
        Optional<Hex> target = targetHex(state, action);
        if (target.isEmpty()) {
            return rejected(ActionValidationCode.INVALID_ARGUMENT,
                    "Target row and column must identify a valid map hex.");
        }
        Hex attackerHex = military.getCurrentHex();
        Hex defenderHex = target.orElseThrow();
        int distance = HexUtils.distance(state.gameMap(), attackerHex, defenderHex);
        if (distance < 1 || distance > 2) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "Combat targets must be one or two hexes away.");
        }
        if (!state.visibleHexes(action.playerId()).contains(
                new model.climate.MapPosition(defenderHex.getRow(), defenderHex.getCol()))) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "A hidden target cannot be attacked through Fog of War.");
        }
        Target targetInfo = target(state, action.playerId(), attackerHex, defenderHex, distance).orElse(null);
        if (targetInfo == null) {
            return rejected(ActionValidationCode.ENTITY_NOT_FOUND,
                    "The target hex contains no attackable enemy unit or structure.");
        }
        if (!state.areEnemies(action.playerId(), targetInfo.ownerId())) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "War must be declared before attacking this player.",
                    Map.of("targetPlayerId", targetInfo.ownerId().toString()));
        }
        List<MilitaryUnit> attackers = attackers(attackerHex, action.playerId(), distance,
                targetInfo.type());
        if (attackers.isEmpty()) {
            return rejected(ActionValidationCode.ACTION_NOT_PERMITTED,
                    "No military unit on the selected hex can reach this target.");
        }
        return PvpCombatEvaluation.accepted(attackerHex, defenderHex,
                targetInfo.type(), targetInfo.ownerId());
    }

    public PvpCombatOutcome execute(
            AuthoritativeMatchState state,
            OwnerId attackerPlayerId,
            PvpCombatEvaluation evaluation
    ) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(attackerPlayerId, "attackerPlayerId");
        if (!Objects.requireNonNull(evaluation, "evaluation").allowed()) {
            throw new IllegalArgumentException("combat evaluation was rejected");
        }
        CombatResult result = evaluation.targetType() == CombatTargetType.UNIT_STACK
                ? resolveUnitBattle(state, attackerPlayerId, evaluation)
                : resolveStructureBattle(state, attackerPlayerId, evaluation);
        if (!result.successful()) throw new IllegalStateException(result.message());
        state.purgeDeadUnits();
        state.resolveDefeatedPlayers();
        state.refreshExploration();
        state.advanceRevision();
        return new PvpCombatOutcome(evaluation.defenderPlayerId(), result);
    }

    private CombatResult resolveUnitBattle(
            AuthoritativeMatchState state,
            OwnerId attackerPlayerId,
            PvpCombatEvaluation evaluation
    ) {
        List<MilitaryUnit> attackers = attackers(evaluation.attackerHex(), attackerPlayerId,
                HexUtils.distance(state.gameMap(), evaluation.attackerHex(), evaluation.defenderHex()),
                CombatTargetType.UNIT_STACK);
        List<MilitaryUnit> defenders = evaluation.defenderHex().getUnits().stream()
                .filter(MilitaryUnit.class::isInstance).map(MilitaryUnit.class::cast)
                .filter(MilitaryUnit::isAlive)
                .filter(unit -> unit.isOwnedBy(evaluation.defenderPlayerId())).toList();
        if (defenders.isEmpty()) throw new IllegalStateException("validated defenders are unavailable");
        attackers.forEach(MilitaryUnit::consumeAttackAction);
        CombatDiceRoller dice = diceFactory.apply(state.requirePlayer(attackerPlayerId).gameState());
        int currentTurn = state.requirePlayer(attackerPlayerId).gameState().getCurrentTurn();
        List<CombatDieRoll> attackerRolls = rolls(attackers, dice, 0, currentTurn, true);
        int defenseBonus = HexUtils.distance(state.gameMap(), evaluation.attackerHex(),
                evaluation.defenderHex()) == 1
                ? state.gameMap().getEdge(evaluation.attackerHex(), evaluation.defenderHex())
                .map(edge -> edge.getDefenseBonus(evaluation.defenderHex(), evaluation.defenderPlayerId()))
                .orElse(0) : 0;
        List<CombatDieRoll> defenderRolls = rolls(defenders, dice, defenseBonus, 0, false);
        int count = Math.min(attackerRolls.size(), defenderRolls.size());
        ArrayList<CombatDiceComparison> comparisons = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            CombatDieRoll attacker = attackerRolls.get(index);
            CombatDieRoll defender = defenderRolls.get(index);
            comparisons.add(new CombatDiceComparison(attacker, defender,
                    attacker.value() > defender.value() ? CombatSide.ATTACKER : CombatSide.DEFENDER));
        }
        int attackerHits = (int) comparisons.stream()
                .filter(comparison -> comparison.winner() == CombatSide.DEFENDER).count();
        int defenderHits = (int) comparisons.stream()
                .filter(comparison -> comparison.winner() == CombatSide.ATTACKER).count();
        DamageReport attackerDamage = damageChain.apply(attackerHits, attackers);
        DamageReport defenderDamage = damageChain.apply(defenderHits, defenders);
        ArrayList<EntityId> defeated = new ArrayList<>(attackerDamage.defeatedUnitIds());
        defeated.addAll(defenderDamage.defeatedUnitIds());
        return new CombatResult(true, "PvP unit battle resolved", CombatTargetType.UNIT_STACK,
                HexUtils.distance(state.gameMap(), evaluation.attackerHex(), evaluation.defenderHex()),
                attackerRolls, defenderRolls, comparisons, attackerDamage.hitsApplied(),
                defenderDamage.hitsApplied(), 0, defeated, false);
    }

    private CombatResult resolveStructureBattle(
            AuthoritativeMatchState state,
            OwnerId attackerPlayerId,
            PvpCombatEvaluation evaluation
    ) {
        int distance = HexUtils.distance(state.gameMap(), evaluation.attackerHex(), evaluation.defenderHex());
        List<MilitaryUnit> attackers = attackers(evaluation.attackerHex(), attackerPlayerId,
                distance, evaluation.targetType());
        CombatStructure structure = structure(state, evaluation, distance).orElse(null);
        if (attackers.isEmpty() || structure == null || !structure.isActive()) {
            return CombatResult.rejected("Validated structure combat is no longer available");
        }
        attackers.forEach(MilitaryUnit::consumeAttackAction);
        int regularDamage = attackers.stream()
                .filter(unit -> unit.getKind() != MilitaryUnitKind.CATAPULT)
                .mapToInt(unit -> structureDamage(unit.getKind())).sum();
        int siegeDamage = attackers.stream()
                .filter(unit -> unit.getKind() == MilitaryUnitKind.CATAPULT)
                .mapToInt(unit -> structureDamage(unit.getKind())).sum();
        int appliedDamage = structure.applyDamage(regularDamage);
        if (structure.isActive()) appliedDamage += structure.applySiegeDamage(siegeDamage);
        int itemDamage = attackers.stream().filter(unit ->
                unit.hasItemEffect(ConsumableItemType.COMBAT,
                        state.requirePlayer(attackerPlayerId).gameState().getCurrentTurn()))
                .mapToInt(ignored -> 5).sum();
        if (structure.isActive()) appliedDamage += structure.applySiegeDamage(itemDamage);
        return new CombatResult(true, "PvP structure attack resolved", evaluation.targetType(), distance,
                List.of(), List.of(), List.of(), 0, 0, appliedDamage, List.of(), !structure.isActive());
    }

    private static Optional<CombatStructure> structure(
            AuthoritativeMatchState state,
            PvpCombatEvaluation evaluation,
            int distance
    ) {
        if (evaluation.targetType() == CombatTargetType.BUILDING) {
            return Optional.ofNullable(evaluation.defenderHex().getBuilding())
                    .map(CombatStructure.class::cast);
        }
        if (evaluation.targetType() != CombatTargetType.WALL || distance != 1) return Optional.empty();
        return state.gameMap().getEdge(evaluation.attackerHex(), evaluation.defenderHex())
                .flatMap(edge -> edge.getWall())
                .filter(wall -> wall.getProtectedHex() == evaluation.defenderHex())
                .map(CombatStructure.class::cast);
    }

    private static int structureDamage(MilitaryUnitKind kind) {
        return switch (kind) {
            case SWORDSMAN -> 10;
            case ARCHER -> 6;
            case CAVALRY -> 9;
            case CATAPULT -> 20;
            case GALLEY, PIRATE -> kind.getStructureDamage();
            case BEAR -> 0;
        };
    }

    private static List<CombatDieRoll> rolls(
            List<MilitaryUnit> units,
            CombatDiceRoller dice,
            int modifier,
            int turn,
            boolean allowItemBonus
    ) {
        return units.stream().map(unit -> {
                    int natural = dice.roll();
                    return allowItemBonus && unit.hasItemEffect(ConsumableItemType.COMBAT, turn)
                            ? CombatDieRoll.withItemBonus(unit.getKind(), natural, modifier)
                            : CombatDieRoll.of(unit.getKind(), natural, modifier);
                })
                .sorted(Comparator.comparingInt(CombatDieRoll::value).reversed()).toList();
    }

    private static List<MilitaryUnit> attackers(
            Hex hex,
            OwnerId ownerId,
            int distance,
            CombatTargetType targetType
    ) {
        return hex.getUnits().stream().filter(MilitaryUnit.class::isInstance)
                .map(MilitaryUnit.class::cast).filter(MilitaryUnit::isAlive)
                .filter(unit -> unit.isOwnedBy(ownerId))
                .filter(unit -> unit.canAttackAtDistance(distance))
                .filter(unit -> targetType != CombatTargetType.UNIT_STACK
                        || unit.getKind().rollsWhenAttackingUnits())
                .toList();
    }

    private static Optional<Target> target(
            AuthoritativeMatchState state,
            OwnerId attacker,
            Hex attackerHex,
            Hex defenderHex,
            int distance
    ) {
        List<OwnerId> militaryOwners = defenderHex.getUnits().stream()
                .filter(MilitaryUnit.class::isInstance).map(MilitaryUnit.class::cast)
                .filter(MilitaryUnit::isAlive).map(MilitaryUnit::getOwnerId)
                .filter(owner -> !owner.equals(attacker))
                .filter(state::containsPlayer).distinct().toList();
        if (militaryOwners.size() == 1) {
            return Optional.of(new Target(CombatTargetType.UNIT_STACK, militaryOwners.get(0)));
        }
        if (militaryOwners.size() > 1) return Optional.empty();
        if (distance == 1) {
            Optional<Wall> wall = state.gameMap().getEdge(attackerHex, defenderHex)
                    .flatMap(edge -> edge.getWall())
                    .filter(Wall::isActive).filter(candidate -> candidate.getProtectedHex() == defenderHex)
                    .filter(candidate -> !candidate.isOwnedBy(attacker))
                    .filter(candidate -> state.containsPlayer(candidate.getOwnerId()));
            if (wall.isPresent()) return Optional.of(new Target(CombatTargetType.WALL,
                    wall.orElseThrow().getOwnerId()));
        }
        if (defenderHex.getBuilding() != null && defenderHex.getBuilding().isActive()
                && !defenderHex.getBuilding().isOwnedBy(attacker)
                && state.containsPlayer(defenderHex.getBuilding().getOwnerId())) {
            return Optional.of(new Target(CombatTargetType.BUILDING,
                    defenderHex.getBuilding().getOwnerId()));
        }
        return Optional.empty();
    }

    private static Optional<Hex> targetHex(AuthoritativeMatchState state, AuthenticatedAction action) {
        try {
            int row = Integer.parseInt(action.argument("targetRow").orElseThrow());
            int column = Integer.parseInt(action.argument("targetColumn").orElseThrow());
            return Optional.ofNullable(state.gameMap().getHex(row, column));
        } catch (NumberFormatException | java.util.NoSuchElementException exception) {
            return Optional.empty();
        }
    }

    private static PvpCombatEvaluation rejected(ActionValidationCode code, String message) {
        return PvpCombatEvaluation.rejected(new ActionRejection(code, message));
    }

    private static PvpCombatEvaluation rejected(
            ActionValidationCode code,
            String message,
            Map<String, String> details
    ) {
        return PvpCombatEvaluation.rejected(new ActionRejection(code, message, details));
    }

    private record Target(CombatTargetType type, OwnerId ownerId) {
    }
}
