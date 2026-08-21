package model.tribe.factory;

import model.map.Hex;
import model.tribe.Tribe;
import model.tribe.TribeType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

public final class TribeFactory {
    private static final Map<TribeType, BiFunction<Hex, Integer, Tribe>> REGISTRY = createRegistry();

    private TribeFactory() {
    }

    public static Tribe create(TribeType type, Hex campHex, int sequence) {
        BiFunction<Hex, Integer, Tribe> factory = REGISTRY.get(Objects.requireNonNull(type, "type"));
        if (factory == null) throw new IllegalArgumentException("Unsupported tribe type: " + type);
        return factory.apply(Objects.requireNonNull(campHex, "campHex"), sequence);
    }

    private static Map<TribeType, BiFunction<Hex, Integer, Tribe>> createRegistry() {
        Map<TribeType, BiFunction<Hex, Integer, Tribe>> registry = new EnumMap<>(TribeType.class);
        for (TribeType type : TribeType.values()) {
            registry.put(type, (hex, sequence) -> new Tribe(type.getDisplayName() + " " + sequence, type, hex));
        }
        return Map.copyOf(registry);
    }
}
