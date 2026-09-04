package model.movement;

import model.map.Hex;
import model.map.TerrainType;
import model.units.Unit;
import model.units.UnitDomain;

public final class TerrainTraversalRules {
    private TerrainTraversalRules() {
    }

    public static boolean canEnter(Unit unit, Hex destination, boolean sailingUnlocked) {
        if (unit == null || destination == null) return false;
        TerrainType terrain = destination.getTerrainType();
        if (terrain.isImpassable()) return false;
        if (unit.getDomain() == UnitDomain.NAVAL) return terrain == TerrainType.SEA;
        return terrain != TerrainType.SEA || sailingUnlocked;
    }
}
