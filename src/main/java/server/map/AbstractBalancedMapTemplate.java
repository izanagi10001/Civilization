package server.map;

import model.map.GameMap;
import model.map.TerrainType;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

abstract class AbstractBalancedMapTemplate implements MultiplayerMapTemplate {
    private final String id;
    private final String displayName;
    private final int width;
    private final int height;
    private final Map<Integer, List<MapSpawn>> layouts;

    AbstractBalancedMapTemplate(
            String id,
            String displayName,
            int width,
            int height,
            Map<Integer, List<MapSpawn>> layouts
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.width = width;
        this.height = height;
        this.layouts = Map.copyOf(Objects.requireNonNull(layouts, "layouts"));
    }

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final String displayName() {
        return displayName;
    }

    @Override
    public final Set<Integer> supportedPlayerCounts() {
        return layouts.keySet();
    }

    @Override
    public final PreparedMultiplayerMap create(int playerCount) {
        List<MapSpawn> spawns = layouts.get(playerCount);
        if (spawns == null) throw new IllegalArgumentException("map does not support " + playerCount + " players");
        BalancedMapBuilder builder = new BalancedMapBuilder(width, height, initialTerrain());
        paintTerrain(builder, playerCount, spawns);
        builder.decorateLand(decorationSalt());
        paintStrategicBoundaries(builder);
        builder.normalizeCoasts();
        builder.allocateAmbientResources(resourceSalt());
        spawns.forEach(builder::prepareStartingArea);
        GameMap map = builder.build();
        paintRivers(map, spawns);
        return new PreparedMultiplayerMap(id, displayName, map, spawns);
    }

    protected TerrainType initialTerrain() {
        return TerrainType.SEA;
    }

    protected abstract void paintTerrain(BalancedMapBuilder builder, int playerCount, List<MapSpawn> spawns);

    protected abstract void paintStrategicBoundaries(BalancedMapBuilder builder);

    protected abstract void paintRivers(GameMap map, List<MapSpawn> spawns);

    protected abstract int decorationSalt();

    protected abstract int resourceSalt();
}
