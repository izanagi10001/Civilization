package model.combat;

import model.game.GameState;
import model.map.Hex;
import model.map.HexUtils;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.units.Bear;
import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;
import model.units.Unit;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class WildlifeCombatResolver {
    private final CombatDiceRoller diceRoller;
    private final CombatDiceService diceService;

    public WildlifeCombatResolver(CombatDiceRoller diceRoller) {
        this.diceRoller = Objects.requireNonNull(diceRoller, "diceRoller");
        diceService = new CombatDiceService(diceRoller);
    }

    public boolean resolve(GameState state, Bear bear, Unit target) {
        if (bear == null || target == null || !bear.isAlive() || !target.isAlive()
                || !state.isPlayerOwned(target) || bear.isOwnedBy(state.getPlayerId())
                || bear.getCurrentHex() == null || target.getCurrentHex() == null
                || HexUtils.distance(state.getGameMap(), bear.getCurrentHex(), target.getCurrentHex()) != 1
                || !bear.consumeAttackInTurn(state.getCurrentTurn())) return false;
        Hex targetHex = target.getCurrentHex();
        List<MilitaryUnit> defenders = targetHex.getUnits().stream()
                .filter(MilitaryUnit.class::isInstance).map(MilitaryUnit.class::cast)
                .filter(Unit::isAlive).filter(state::isPlayerOwned)
                .sorted(Comparator.comparing(MilitaryUnit::getKind)).toList();
        String outcome;
        if (defenders.isEmpty()) {
            outcome = damageDescription(target, target.applyDamage(Bear.ATTACK_DAMAGE))
                    + " No military defenders were present.";
        } else {
            defenders.forEach(MilitaryUnit::consumeAttackAction);
            MilitaryUnit firstDefender = defenders.get(0);
            int wallBonus = state.getGameMap().getEdge(bear.getCurrentHex(), targetHex)
                    .map(edge -> edge.getDefenseBonus(targetHex, firstDefender.getOwnerId())).orElse(0);
            List<CombatDieRoll> attackRolls = List.of(CombatDieRoll.of(MilitaryUnitKind.BEAR, diceRoller.roll(), 0));
            List<CombatDieRoll> defenseRolls = List.of(
                            CombatDieRoll.of(firstDefender.getKind(), diceRoller.roll(), wallBonus),
                            CombatDieRoll.of(firstDefender.getKind(), diceRoller.roll(), wallBonus)).stream()
                    .sorted(Comparator.comparingInt(CombatDieRoll::value).reversed()).toList();
            boolean defenseWon = diceService.compare(attackRolls, defenseRolls).get(0).winner() == CombatSide.DEFENDER;
            outcome = "Bear die: " + attackRolls.get(0).value() + "; defender dice: "
                    + defenseRolls.stream().map(CombatDieRoll::value).toList()
                    + (wallBonus > 0 ? " (wall bonus +" + wallBonus + ", capped at 6)" : "")
                    + ". Highest dice compared; ties favor the defender. ";
            if (defenseWon) {
                bear.consume();
                outcome += "Defense won: bear defeated, defenders unharmed.";
            } else {
                outcome += "Bear won: " + damageDescription(firstDefender,
                        firstDefender.applyDamage(Bear.ATTACK_DAMAGE));
            }
        }
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.WILDLIFE_COMBAT, "Bear attack at (" + targetHex.getRow() + ", "
                + targetHex.getCol() + "). " + outcome));
        state.purgeDeadUnits();
        return true;
    }

    private String damageDescription(Unit unit, int damage) {
        return unit.getClass().getSimpleName() + " lost " + damage + " HP; "
                + (unit.isAlive() ? unit.getHitPoints() + "/" + unit.getMaxHitPoints() + " HP remain." : "unit defeated.");
    }
}
