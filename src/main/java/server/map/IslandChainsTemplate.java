package server.map;

import model.map.GameMap;
import model.map.TerrainType;

import java.util.List;
import java.util.Map;

final class IslandChainsTemplate extends AbstractBalancedMapTemplate {
    IslandChainsTemplate() {
        super(
                "ISLAND_CHAINS",
                "Island Chains",
                54,
                42,
                Map.of(
                        2, List.of(spawn(0, 12, 12), spawn(1, 30, 42)),
                        3, List.of(spawn(0, 10, 19), spawn(1, 10, 39), spawn(2, 30, 29)),
                        4, List.of(spawn(0, 8, 12), spawn(1, 8, 35),
                                spawn(2, 31, 23), spawn(3, 31, 46))
                )
        );
    }

    @Override
    protected void paintTerrain(BalancedMapBuilder builder, int playerCount, List<MapSpawn> spawns) {
        for (MapSpawn spawn : spawns) {
            builder.paintEllipse(spawn.row(), spawn.column(), 8, 9, TerrainType.PLAINS);
        }
        builder.paintEllipse(20, 27, 5, 7, TerrainType.PLAINS);
        builder.paintEllipse(20, 4, 4, 4, TerrainType.PLAINS);
        builder.paintEllipse(20, 50, 4, 3, TerrainType.PLAINS);
    }

    @Override
    protected void paintStrategicBoundaries(BalancedMapBuilder builder) {
        builder.setTerrain(18, 25, TerrainType.MOUNTAIN_RANGE);
        builder.setTerrain(19, 26, TerrainType.MOUNTAIN_RANGE);
        builder.setTerrain(20, 27, TerrainType.VOLCANO);
        builder.setTerrain(21, 28, TerrainType.MOUNTAIN_RANGE);
        builder.setTerrain(22, 29, TerrainType.MOUNTAIN_RANGE);
    }

    @Override
    protected void paintRivers(GameMap map, List<MapSpawn> spawns) {
        for (MapSpawn spawn : spawns) {
            BalancedMapBuilder.addVerticalRiver(
                    map,
                    spawn.column() + 2,
                    Math.max(0, spawn.row() - 4),
                    Math.min(map.getHeight() - 1, spawn.row() + 4)
            );
        }
    }

    @Override
    protected int decorationSalt() {
        return 37;
    }

    @Override
    protected int resourceSalt() {
        return 307;
    }

    private static MapSpawn spawn(int index, int row, int column) {
        return new MapSpawn(index, row, column);
    }
}
