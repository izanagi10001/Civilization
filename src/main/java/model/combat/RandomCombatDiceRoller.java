package model.combat;

import model.random.RandomSource;

import java.util.Objects;

public final class RandomCombatDiceRoller implements CombatDiceRoller {
    private final RandomSource randomSource;

    public RandomCombatDiceRoller(RandomSource randomSource) {
        this.randomSource = Objects.requireNonNull(randomSource, "randomSource");
    }

    @Override
    public int roll() {
        return randomSource.nextInt(1, 7);
    }
}
