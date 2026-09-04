package server.map;

import model.map.GameMap;
import model.map.TerrainType;

import java.util.List;
import java.util.Map;

final class TwinContinentsTemplate extends AbstractBalancedMapTemplate {
    TwinContinentsTemplate() {
        super(
                "TWIN_CONTINENTS",
                "Twin Continents",
                56,
                42,
                Map.of(
                        2, List.of(spawn(0, 20, 15), spawn(1, 20, 40)),
                        3, List.of(spawn(0, 10, 15), spawn(1, 10, 35), spawn(2, 30, 25)),
                        4, List.of(spawn(0, 9, 12), spawn(1, 9, 33),
                                spawn(2, 30, 23), spawn(3, 30, 44))
                )
        );
    }

    @Override
    protected void paintTerrain(BalancedMapBuilder builder, int playerCount, List<MapSpawn> spawns) {
        builder.paintEllipse(20, 16, 19, 11, TerrainType.PLAINS);
        builder.paintEllipse(20, 40, 19, 11, TerrainType.PLAINS);
        builder.paintEllipse(20, 4, 6, 4, TerrainType.PLAINS);
        builder.paintEllipse(20, 52, 6, 3, TerrainType.PLAINS);
    }

    @Override
    protected void paintStrategicBoundaries(BalancedMapBuilder builder) {
        for (int row = 15; row <= 25; row++) builder.setTerrain(row, 18, TerrainType.MOUNTAIN_RANGE);
        for (int row = 8; row <= 17; row++) builder.setTerrain(row, 42, TerrainType.MOUNTAIN_RANGE);
        builder.setTerrain(20, 18, TerrainType.PLAINS);
        builder.setTerrain(12, 42, TerrainType.PLAINS);
    }

    @Override
    protected void paintRivers(GameMap map, List<MapSpawn> spawns) {
        BalancedMapBuilder.addVerticalRiver(map, 12, 8, 33);
        BalancedMapBuilder.addVerticalRiver(map, 45, 9, 32);
    }

    @Override
    protected int decorationSalt() {
        return 23;
    }

    @Override
    protected int resourceSalt() {
        return 211;
    }

    private static MapSpawn spawn(int index, int row, int column) {
        return new MapSpawn(index, row, column);
    }
}
