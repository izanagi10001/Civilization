package server.visibility;

import model.climate.MapPosition;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class VisibleAreaCalculator {
    public Set<MapPosition> calculate(GameMap map, Hex origin, int radius) {
        Objects.requireNonNull(map, "map");
        if (origin == null || radius < 0 || map.getHex(origin.getRow(), origin.getCol()) != origin) {
            return Set.of();
        }
        LinkedHashSet<MapPosition> visible = new LinkedHashSet<>();
        ArrayDeque<Hex> frontier = new ArrayDeque<>();
        Map<Hex, Integer> distances = new LinkedHashMap<>();
        frontier.add(origin);
        distances.put(origin, 0);
        while (!frontier.isEmpty()) {
            Hex current = frontier.removeFirst();
            int distance = distances.get(current);
            visible.add(new MapPosition(current.getRow(), current.getCol()));
            if (distance >= radius || current != origin && current.getTerrainType().isImpassable()) continue;
            for (Hex neighbor : HexUtils.getNeighbors(current.getRow(), current.getCol(), map.getGrid())) {
                if (distances.putIfAbsent(neighbor, distance + 1) == null) frontier.addLast(neighbor);
            }
        }
        return Set.copyOf(visible);
    }
}
