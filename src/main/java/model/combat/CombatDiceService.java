package model.combat;

import model.units.MilitaryUnit;
import model.units.MilitaryUnitKind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class CombatDiceService {
    private final CombatDiceRoller diceRoller;

    public CombatDiceService(CombatDiceRoller diceRoller) {
        this.diceRoller = Objects.requireNonNull(diceRoller, "diceRoller");
    }

    public List<CombatDieRoll> rollAttackDice(List<MilitaryUnit> units) {
        return rollByKind(units, 0, true);
    }

    public List<CombatDieRoll> rollAttackDice(List<MilitaryUnit> units, int modifier) {
        return rollByKind(units, modifier, true);
    }

    public List<CombatDieRoll> rollDefenseDice(List<MilitaryUnit> units, int modifier) {
        return rollByKind(units, modifier, false);
    }

    private List<CombatDieRoll> rollByKind(List<MilitaryUnit> units, int modifier, boolean attacking) {
        Map<MilitaryUnitKind, MilitaryUnit> representatives = new EnumMap<>(MilitaryUnitKind.class);
        for (MilitaryUnit unit : units) {
            boolean eligible = attacking
                    ? unit.getKind().rollsWhenAttackingUnits()
                    : unit.getKind().rollsWhenDefendingUnits();
            if (eligible) representatives.putIfAbsent(unit.getKind(), unit);
        }
        return representatives.keySet().stream()
                .map(kind -> CombatDieRoll.of(kind, diceRoller.roll(), modifier))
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
