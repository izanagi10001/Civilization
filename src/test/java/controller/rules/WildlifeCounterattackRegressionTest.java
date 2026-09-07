package controller.rules;

import model.combat.CombatResolver;
import model.combat.CombatResult;
import model.combat.CombatSide;
import model.combat.damage.MilitaryDamageChain;
import model.disaster.BearBehaviorService;
import model.entity.OwnerId;
import model.game.GameState;
import model.units.Archer;
import model.units.Bear;
import model.units.Cavalry;
import model.units.Swordsman;
import model.units.Unit;
import model.units.Worker;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;

import static controller.rules.RulesFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class WildlifeCounterattackRegressionTest {
    @Test
    void healthySwordsmanSurvivesEveryLosingOrTiedFirstRollAgainstBear() {
        for (int attack = 1; attack <= 6; attack++) {
            for (int defense = Math.min(6, attack + Swordsman.BEAR_ATTACK_ROLL_BONUS); defense <= 6; defense++) {
                GameState state = game();
                Bear bear = addBear(state);
                Swordsman sword = addSword(state);

                CombatResult result = attack(state, 2, attack, defense);

                assertTrue(result.successful());
                assertEquals(65, sword.getHitPoints(), attack + " versus " + defense);
                assertTrue(sword.isAlive());
                assertEquals(1, sword.getActionPoints());
                assertEquals(120, bear.getHitPoints());
                assertEquals(0, bear.getActionPoints());
                assertEquals(1, result.attackerHitsTaken());
                assertEquals(0, result.defenderHitsTaken());
                assertEquals(CombatSide.DEFENDER, result.comparisons().get(0).winner());
                assertTrue(result.defeatedUnitIds().isEmpty());
                assertTrue(result.message().contains("35 HP"));
            }
        }
    }

    @Test
    void swordsmanWildlifeBonusRaisesItsAttackWinChanceFromFifteenToTwentyDicePairs() {
        int wins = 0;
        for (int attack = 1; attack <= 6; attack++) {
            for (int defense = 1; defense <= 6; defense++) {
                GameState state = game();
                addBear(state);
                addSword(state);
                CombatResult result = attack(state, 2, attack, defense);
                assertEquals(Swordsman.BEAR_ATTACK_ROLL_BONUS,
                        result.attackerRolls().get(0).modifier());
                if (result.comparisons().get(0).winner() == CombatSide.ATTACKER) wins++;
            }
        }
        assertEquals(20, wins);
    }

    @Test
    void winningRollDealsThirtyFiveHpWithoutHurtingTheSwordsman() {
        for (int attack = 2; attack <= 6; attack++) for (int defense = 1; defense < attack; defense++) {
            GameState state = game();
            Bear bear = addBear(state);
            Swordsman sword = addSword(state);

            CombatResult result = attack(state, 2, attack, defense);

            assertTrue(bear.isAlive());
            assertEquals(85, bear.getHitPoints());
            assertEquals(100, sword.getHitPoints());
            assertEquals(1, sword.getActionPoints());
            assertEquals(0, result.attackerHitsTaken());
            assertEquals(1, result.defenderHitsTaken());
            assertTrue(result.defeatedUnitIds().isEmpty());
            assertSame(bear, state.findUnit(bear.getId()).orElseThrow());
            assertTrue(result.message().contains("85/120 HP remain"));
        }
    }

    @Test
    void counterattackAndAiShareOneAttackBudgetWithoutRefillingAp() {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = addSword(state);
        attack(state, 2, 1, 6);
        BearBehaviorService ai = new BearBehaviorService();

        ai.process(state, () -> { throw new AssertionError("Bear already attacked this turn"); });
        ai.process(state, () -> { throw new AssertionError("AI must be idempotent"); });
        assertEquals(65, sword.getHitPoints());
        assertEquals(0, bear.getActionPoints());

        state.advanceTurn();
        sword.resetActionPoints();
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(6, 1, 1));
        ai.process(state, dice::removeFirst);
        assertTrue(dice.isEmpty());
        assertEquals(30, sword.getHitPoints());
        CombatResult secondAttack = attack(state, 2, 1, 6);
        assertEquals(30, sword.getHitPoints());
        assertEquals(0, secondAttack.attackerHitsTaken());
        assertEquals(0, bear.getActionPoints());
    }

    @Test
    void repeatedAttacksAndSaveLoadCannotResetCounterattackLimit() throws Exception {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = addSword(state);
        attack(state, 2, 1, 6);
        GameState loaded = roundTrip(state);
        Swordsman loadedSword = (Swordsman) loaded.findUnit(sword.getId()).orElseThrow();
        Bear loadedBear = (Bear) loaded.findUnit(bear.getId()).orElseThrow();

        CombatResult result = attack(loaded, 2, 1, 6);
        new BearBehaviorService().process(loaded, () -> { throw new AssertionError("No second bear attack"); });

        assertEquals(65, loadedSword.getHitPoints());
        assertEquals(0, result.attackerHitsTaken());
        assertEquals(0, loadedBear.getActionPoints());
        assertEquals(120, loadedBear.getHitPoints());
        assertEquals(0, loadedSword.getActionPoints());
    }

    @Test
    void newTurnRefreshesBearApOnceAndPermitsOnlyOneMoreCounterattack() {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = addSword(state);
        attack(state, 2, 1, 6);
        attack(state, 2, 1, 6);
        assertEquals(65, sword.getHitPoints());
        assertEquals(0, bear.getActionPoints());

        state.advanceTurn();
        sword.resetActionPoints();
        attack(state, 2, 1, 6);
        assertEquals(30, sword.getHitPoints());
        assertEquals(0, bear.getActionPoints());
        new BearBehaviorService().process(state, () -> { throw new AssertionError("No AP refill or extra attack"); });
        assertEquals(30, sword.getHitPoints());
        assertEquals(0, bear.getActionPoints());
    }

    @Test
    void woundedSwordsmanStillDiesToLethalPhysicalDamageAndIsRemoved() {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = addSword(state);
        sword.applyDamage(70);

        CombatResult result = attack(state, 2, 1, 6);

        assertFalse(sword.isAlive());
        assertEquals(0, sword.getHitPoints());
        assertTrue(state.findUnit(sword.getId()).isEmpty());
        assertFalse(hex(state, 2).containsUnit(sword));
        assertEquals(List.of(sword.getId()), result.defeatedUnitIds());
        assertTrue(result.message().contains("30 HP"));
        assertTrue(bear.isAlive());
    }

    @Test
    void onePhysicalHitUsesSwordFirstPriorityAndDoesNotSpillIntoOtherUnits() {
        GameState state = game();
        addBear(state);
        Archer archer = new Archer(state.getPlayerId(), hex(state, 2));
        Cavalry cavalry = new Cavalry(state.getPlayerId(), hex(state, 2));
        Worker worker = new Worker(state.getPlayerId(), hex(state, 2));
        Swordsman sword = addSword(state);
        Swordsman reserve = addSword(state);
        sword.applyDamage(80);
        for (Unit unit : List.of(archer, cavalry, worker)) assertTrue(state.addUnit(unit));

        CombatResult result = attack(state, 2, 1, 2, 3, 6);

        assertFalse(sword.isAlive());
        for (Unit unit : List.of(reserve, archer, cavalry, worker)) assertEquals(100, unit.getHitPoints());
        assertEquals(1, result.attackerHitsTaken());
        assertEquals(List.of(sword.getId()), result.defeatedUnitIds());
        assertEquals(4, worker.getActionPoints());
    }

    @Test
    void bearCannotCounterattackArcherTwoHexesAway() {
        GameState state = game();
        Bear bear = addBear(state);
        Archer archer = new Archer(state.getPlayerId(), hex(state, 3));
        assertTrue(state.addUnit(archer));

        CombatResult result = attack(state, 3, 1, 6);

        assertEquals(100, archer.getHitPoints());
        assertEquals(1, archer.getActionPoints());
        assertEquals(120, bear.getHitPoints());
        assertEquals(0, result.attackerHitsTaken());
        assertTrue(result.message().contains("range"));
    }

    @Test
    void exhaustedBearCanDefendButCannotDamageOrRefundSpentAp() {
        GameState state = game();
        Bear bear = addBear(state);
        Swordsman sword = addSword(state);
        bear.decreaseActionPoints(2);

        CombatResult result = attack(state, 2, 1, 6);
        new BearBehaviorService().process(state, () -> { throw new AssertionError("No AP for attack"); });

        assertEquals(100, sword.getHitPoints());
        assertEquals(0, result.attackerHitsTaken());
        assertEquals(0, bear.getActionPoints());
    }

    @Test
    void oneApPreventsASecondCounterattackFromTheSameBearStack() {
        GameState state = game();
        Bear first = addBear(state);
        Bear second = addBear(state);
        Swordsman sword = addSword(state);

        CombatResult firstResult = attack(state, 2, 1, 6);
        assertEquals(1, firstResult.defenderRolls().size());
        assertEquals(65, sword.getHitPoints());
        assertEquals(0, first.getActionPoints());
        assertEquals(0, second.getActionPoints());
        attack(state, 2, 1, 6);
        assertEquals(65, sword.getHitPoints());
        assertEquals(0, first.getActionPoints());
        assertEquals(0, second.getActionPoints());
        sword.resetActionPoints();
        CombatResult thirdResult = attack(state, 2, 1, 6);
        assertEquals(65, sword.getHitPoints());
        assertEquals(0, thirdResult.attackerHitsTaken());
    }

    @Test
    void regularArmyCombatStillUsesFullDiceHitsAndDefenderWinsTies() {
        GameState state = game();
        Swordsman enemy = new Swordsman(OwnerId.create(), hex(state, 1));
        assertTrue(state.addUnit(enemy));
        Swordsman sword = addSword(state);

        CombatResult result = attack(state, 2, 4, 4);

        assertFalse(sword.isAlive());
        assertEquals(100, enemy.getHitPoints());
        assertEquals(1, result.attackerHitsTaken());
        assertEquals(CombatSide.DEFENDER, result.comparisons().get(0).winner());
    }

    @Test
    void savingBeforePlayerAttackReplaysTheSameDiceAndDamage() throws Exception {
        GameState state = game();
        addBear(state);
        Swordsman sword = addSword(state);
        GameState loaded = roundTrip(state);

        CombatResult original = new CombatResolver(state).attackUnits(hex(state, 2), hex(state, 1));
        CombatResult replay = new CombatResolver(loaded).attackUnits(hex(loaded, 2), hex(loaded, 1));

        assertEquals(original, replay);
        assertEquals(state.getRandomSource().getState(), loaded.getRandomSource().getState());
        assertEquals(sword.getHitPoints(), loaded.findUnit(sword.getId()).orElseThrow().getHitPoints());
    }

    private Bear addBear(GameState state) {
        Bear bear = new Bear(state.getClimateState().getWildlifeOwnerId(), hex(state, 1), hex(state, 1));
        assertTrue(state.addUnit(bear));
        return bear;
    }

    private Swordsman addSword(GameState state) {
        Swordsman sword = new Swordsman(state.getPlayerId(), hex(state, 2));
        assertTrue(state.addUnit(sword));
        return sword;
    }

    private CombatResult attack(GameState state, int column, Integer... rolls) {
        ArrayDeque<Integer> dice = new ArrayDeque<>(List.of(rolls));
        CombatResult result = new CombatResolver(state, dice::removeFirst, new MilitaryDamageChain())
                .attackUnits(hex(state, column), hex(state, 1));
        assertTrue(result.successful(), result.message());
        assertTrue(dice.isEmpty());
        return result;
    }
}
