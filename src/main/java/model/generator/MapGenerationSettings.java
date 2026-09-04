package model.generator;

import java.io.Serial;
import java.io.Serializable;

public record MapGenerationSettings(int width, int height) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int MINIMUM_DIMENSION = 12;
    public static final int MAXIMUM_DIMENSION = 64;
    public static final int REFERENCE_AREA = 400;
    public static final MapGenerationSettings STANDARD = new MapGenerationSettings(40, 32);

    public MapGenerationSettings {
        if (width < MINIMUM_DIMENSION || width > MAXIMUM_DIMENSION
                || height < MINIMUM_DIMENSION || height > MAXIMUM_DIMENSION) {
            throw new IllegalArgumentException("Map dimensions must be between 12 and 64 hexes");
        }
    }

    public int area() {
        return Math.multiplyExact(width, height);
    }

    public int scaleFeatureCount(int referenceCount) {
        if (referenceCount < 0) throw new IllegalArgumentException("referenceCount");
        if (referenceCount == 0) return 0;
        return Math.max(1, (int) Math.round((double) referenceCount * area() / REFERENCE_AREA));
    }
}
