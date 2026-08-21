package model.movement;

import model.map.Hex;
import model.map.TerrainType;
import model.units.Unit;

public final class TerrainTraversalRules {
    private TerrainTraversalRules() {
    }

    public static boolean canEnter(Unit unit, Hex destination, boolean sailingUnlocked) {
        if (unit == null || destination == null) return false;
        TerrainType terrain = destination.getTerrainType();
        if (terrain.isImpassable()) return false;
        return terrain != TerrainType.SEA || sailingUnlocked;
    }
}
