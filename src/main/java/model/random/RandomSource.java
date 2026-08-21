package model.random;

import java.io.Serializable;

public interface RandomSource extends Serializable {
    long nextLong();

    int nextInt(int bound);

    double nextDouble();

    long getInitialSeed();

    long getState();

    default int nextInt(int origin, int bound) {
        if (origin >= bound) {
            throw new IllegalArgumentException("origin must be less than bound");
        }
        return origin + nextInt(bound - origin);
    }

    default boolean chance(double probability) {
        if (probability < 0.0 || probability > 1.0 || Double.isNaN(probability)) {
            throw new IllegalArgumentException("probability must be between zero and one");
        }
        return nextDouble() < probability;
    }
}
