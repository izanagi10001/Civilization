package model.random;

import java.io.Serial;

public final class DeterministicRandom implements RandomSource {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;
    private static final long MIX_MULTIPLIER_ONE = 0xBF58476D1CE4E5B9L;
    private static final long MIX_MULTIPLIER_TWO = 0x94D049BB133111EBL;
    private static final double DOUBLE_UNIT = 0x1.0p-53;

    private final long initialSeed;
    private long state;

    public DeterministicRandom(long seed) {
        this.initialSeed = seed;
        this.state = seed;
    }

    @Override
    public long nextLong() {
        long value = state += GOLDEN_GAMMA;
        value = (value ^ (value >>> 30)) * MIX_MULTIPLIER_ONE;
        value = (value ^ (value >>> 27)) * MIX_MULTIPLIER_TWO;
        return value ^ (value >>> 31);
    }

    @Override
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        long bits = nextLong() >>> 1;
        long value = bits % bound;
        while (bits - value + bound - 1 < 0L) {
            bits = nextLong() >>> 1;
            value = bits % bound;
        }
        return (int) value;
    }

    @Override
    public double nextDouble() {
        return (nextLong() >>> 11) * DOUBLE_UNIT;
    }

    @Override
    public long getInitialSeed() {
        return initialSeed;
    }

    @Override
    public long getState() {
        return state;
    }
}
