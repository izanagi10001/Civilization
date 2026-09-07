package server.map;

import model.map.GameMap;
import model.map.Hex;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record PreparedMultiplayerMap(
        String mapId,
        String displayName,
        GameMap gameMap,
        List<MapSpawn> spawns
) {
    public PreparedMultiplayerMap {
        mapId = requireText(mapId, "mapId");
        displayName = requireText(displayName, "displayName");
        Objects.requireNonNull(gameMap, "gameMap");
        spawns = List.copyOf(Objects.requireNonNull(spawns, "spawns"));
        if (spawns.size() < 2 || spawns.size() > 4) {
            throw new IllegalArgumentException("prepared map requires two to four spawns");
        }
        Set<String> coordinates = new HashSet<>();
        for (int index = 0; index < spawns.size(); index++) {
            MapSpawn spawn = spawns.get(index);
            if (spawn.index() != index) throw new IllegalArgumentException("spawn indexes must be contiguous");
            if (gameMap.getHex(spawn.row(), spawn.column()) == null) {
                throw new IllegalArgumentException("spawn is outside the map");
            }
            if (!coordinates.add(spawn.row() + ":" + spawn.column())) {
                throw new IllegalArgumentException("spawn coordinates must be unique");
            }
        }
    }

    public Hex spawnHex(int playerIndex) {
        if (playerIndex < 0 || playerIndex >= spawns.size()) {
            throw new IndexOutOfBoundsException("playerIndex");
        }
        MapSpawn spawn = spawns.get(playerIndex);
        return gameMap.getHex(spawn.row(), spawn.column());
    }

    private static String requireText(String value, String field) {
        String text = Objects.requireNonNull(value, field).trim();
        if (text.isEmpty()) throw new IllegalArgumentException(field + " cannot be blank");
        return text;
    }
}
