package model.disaster;

import model.climate.MapPosition;
import model.map.Hex;

import java.util.List;

final class DisasterSupport {
    private DisasterSupport() {
    }

    static List<MapPosition> positions(List<Hex> hexes) {
        return hexes.stream().map(hex -> new MapPosition(hex.getRow(), hex.getCol())).toList();
    }

    static boolean isVisible(List<Hex> hexes) {
        return hexes.stream().anyMatch(Hex::isDiscovered);
    }
}
