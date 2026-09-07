package server.map;

import java.util.List;
import java.util.Objects;

public record MapBalanceReport(
        String mapId,
        int playerCount,
        int minimumSpawnDistance,
        int maximumNearestSpawnDistance,
        List<String> violations
) {
    public MapBalanceReport {
        mapId = Objects.requireNonNull(mapId, "mapId");
        if (playerCount < 2) throw new IllegalArgumentException("playerCount must be at least two");
        if (minimumSpawnDistance < 0 || maximumNearestSpawnDistance < 0) {
            throw new IllegalArgumentException("spawn distances cannot be negative");
        }
        violations = List.copyOf(Objects.requireNonNull(violations, "violations"));
    }

    public boolean valid() {
        return violations.isEmpty();
    }
}
