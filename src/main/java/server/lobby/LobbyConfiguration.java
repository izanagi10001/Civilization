package server.lobby;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public record LobbyConfiguration(
        int minimumPlayers,
        int maximumPlayers,
        Set<String> availableMapIds
) {
    private static final int MAXIMUM_MAPS = 32;
    private static final Pattern MAP_ID = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");

    public LobbyConfiguration {
        if (minimumPlayers < 2) throw new IllegalArgumentException("minimumPlayers must be at least two");
        if (maximumPlayers < minimumPlayers || maximumPlayers > 64) {
            throw new IllegalArgumentException("maximumPlayers must be between minimumPlayers and 64");
        }
        Objects.requireNonNull(availableMapIds, "availableMapIds");
        LinkedHashSet<String> maps = new LinkedHashSet<>();
        for (String mapId : availableMapIds) {
            String value = Objects.requireNonNull(mapId, "mapId").trim();
            if (!MAP_ID.matcher(value).matches()) {
                throw new IllegalArgumentException("map IDs must be uppercase protocol tokens");
            }
            maps.add(value);
        }
        if (maps.isEmpty()) throw new IllegalArgumentException("at least one map must be available");
        if (maps.size() > MAXIMUM_MAPS) {
            throw new IllegalArgumentException("no more than " + MAXIMUM_MAPS + " maps can be available");
        }
        availableMapIds = Collections.unmodifiableSet(maps);
    }

    public boolean supportsMap(String mapId) {
        return availableMapIds.contains(Objects.requireNonNull(mapId, "mapId"));
    }
}
