package model.disaster;

import model.climate.MapPosition;
import model.map.Hex;

import java.util.List;
import java.util.Collection;
import java.util.LinkedHashSet;

final class DisasterSupport {
    private DisasterSupport() {
    }

    static List<MapPosition> positions(List<Hex> hexes) {
        return hexes.stream().map(hex -> new MapPosition(hex.getRow(), hex.getCol())).toList();
    }

    static boolean isVisible(List<Hex> hexes) {
        return hexes.stream().anyMatch(Hex::isDiscovered);
    }

    @SafeVarargs
    static List<Hex> distinct(Collection<Hex>... groups) {
        LinkedHashSet<Hex> result = new LinkedHashSet<>();
        for (Collection<Hex> group : groups) result.addAll(group);
        return List.copyOf(result);
    }
}
