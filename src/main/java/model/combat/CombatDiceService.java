package model.combat;

import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToIntFunction;

public final class CombatDiceService {
    private final CombatDiceRoller diceRoller;

    public CombatDiceService(CombatDiceRoller diceRoller) {
        this.diceRoller = Objects.requireNonNull(diceRoller, "diceRoller");
    }

    public List<CombatDieRoll> rollAttackDice(List<MilitaryUnit> units) {
        return rollAttackDice(units, 0);
    }

    public List<CombatDieRoll> rollAttackDice(List<MilitaryUnit> units, int modifier) {
        return rollByKind(units, ignored -> modifier, true);
    }

    public List<CombatDieRoll> rollAttackDiceByKind(
            List<MilitaryUnit> units, ToIntFunction<MilitaryUnitKind> modifierByKind) {
        return rollByKind(units, Objects.requireNonNull(modifierByKind, "modifierByKind"), true);
    }

    public List<CombatDieRoll> rollDefenseDice(List<MilitaryUnit> units, int modifier) {
        return rollByKind(units, ignored -> modifier, false);
    }

    private List<CombatDieRoll> rollByKind(List<MilitaryUnit> units,
                                           ToIntFunction<MilitaryUnitKind> modifierByKind,
                                           boolean attacking) {
        Map<MilitaryUnitKind, MilitaryUnit> representatives = new EnumMap<>(MilitaryUnitKind.class);
        for (MilitaryUnit unit : units) {
            boolean eligible = attacking
                    ? unit.getKind().rollsWhenAttackingUnits()
                    : unit.getKind().rollsWhenDefendingUnits();
            if (eligible) representatives.putIfAbsent(unit.getKind(), unit);
        }
        return representatives.keySet().stream()
                .map(kind -> CombatDieRoll.of(kind, diceRoller.roll(), modifierByKind.applyAsInt(kind)))
                .sorted(Comparator.comparingInt(CombatDieRoll::value).reversed())
                .toList();
    }

    public List<CombatDiceComparison> compare(List<CombatDieRoll> attackerRolls,
                                               List<CombatDieRoll> defenderRolls) {
        int comparedRolls = Math.min(attackerRolls.size(), defenderRolls.size());
        List<CombatDiceComparison> result = new ArrayList<>(comparedRolls);
        for (int index = 0; index < comparedRolls; index++) {
            CombatDieRoll attackerRoll = attackerRolls.get(index);
            CombatDieRoll defenderRoll = defenderRolls.get(index);
            CombatSide winner = attackerRoll.value() > defenderRoll.value()
                    ? CombatSide.ATTACKER
                    : CombatSide.DEFENDER;
            result.add(new CombatDiceComparison(attackerRoll, defenderRoll, winner));
        }
        return List.copyOf(result);
    }
}
