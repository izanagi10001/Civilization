package server.map;

import model.map.GameMap;
import model.map.TerrainType;

import java.util.List;
import java.util.Map;

final class BalancedPangaeaTemplate extends AbstractBalancedMapTemplate {
    BalancedPangaeaTemplate() {
        super(
                "BALANCED_PANGAEA",
                "Balanced Pangaea",
                56,
                42,
                Map.of(
                        2, List.of(spawn(0, 10, 19), spawn(1, 27, 43)),
                        3, List.of(spawn(0, 11, 19), spawn(1, 11, 35), spawn(2, 27, 27)),
                        4, List.of(spawn(0, 8, 18), spawn(1, 8, 39),
                                spawn(2, 29, 28), spawn(3, 29, 49))
                )
        );
    }

    @Override
    protected void paintTerrain(BalancedMapBuilder builder, int playerCount, List<MapSpawn> spawns) {
        builder.paintEllipse(20, 27, 19, 26, TerrainType.PLAINS);
        builder.paintEllipse(15, 12, 8, 9, TerrainType.PLAINS);
        builder.paintEllipse(27, 43, 8, 10, TerrainType.PLAINS);
    }

    @Override
    protected void paintStrategicBoundaries(BalancedMapBuilder builder) {
        for (int row = 8; row <= 15; row++) builder.setTerrain(row, 27, TerrainType.MOUNTAIN_RANGE);
        for (int row = 25; row <= 32; row++) builder.setTerrain(row, 35, TerrainType.MOUNTAIN_RANGE);
        builder.setTerrain(12, 28, TerrainType.MOUNTAIN_RANGE);
        builder.setTerrain(29, 34, TerrainType.MOUNTAIN_RANGE);
    }

    @Override
    protected void paintRivers(GameMap map, List<MapSpawn> spawns) {
        BalancedMapBuilder.addVerticalRiver(map, 15, 8, 31);
        BalancedMapBuilder.addVerticalRiver(map, 42, 11, 34);
    }

    @Override
    protected int decorationSalt() {
        return 11;
    }

    @Override
    protected int resourceSalt() {
        return 101;
    }

    private static MapSpawn spawn(int index, int row, int column) {
        return new MapSpawn(index, row, column);
    }
}
