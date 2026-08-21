package model.economy;

import model.resources.ResourceType;

import java.io.Serial;
import java.io.Serializable;
import java.util.EnumMap;
import java.util.Map;

public record ResourceFlowReport(int turn, Map<ResourceType, Integer> netChanges) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public ResourceFlowReport {
        if (turn < 0) throw new IllegalArgumentException("turn");
        EnumMap<ResourceType, Integer> safeChanges = new EnumMap<>(ResourceType.class);
        for (ResourceType type : ResourceType.values()) {
            safeChanges.put(type, netChanges == null ? 0 : netChanges.getOrDefault(type, 0));
        }
        netChanges = Map.copyOf(safeChanges);
    }

    public static ResourceFlowReport empty() {
        return new ResourceFlowReport(0, Map.of());
    }

    public int getNetChange(ResourceType type) {
        return netChanges.getOrDefault(type, 0);
    }
}
