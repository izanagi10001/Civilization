package view.map.improvement;

import model.buildings.Building;
import model.buildings.Farm;
import model.buildings.IronMine;
import model.buildings.StoneMine;

import java.util.Map;

public final class ImprovementArt {
    private static final Map<Class<? extends Building>, ImprovementPainter> PAINTERS = Map.of(
            Farm.class, new FarmPainter(),
            StoneMine.class, new StoneMinePainter(),
            IronMine.class, new IronMinePainter());

    private ImprovementArt() {
    }

    public static ImprovementPainter forBuilding(Building building) {
        return building == null || !building.isActive() ? null : PAINTERS.get(building.getClass());
    }
}
