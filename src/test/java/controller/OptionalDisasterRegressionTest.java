package controller;

import controller.movement.MovementController;
import model.buildings.Dock;
import model.buildings.Farm;
import model.buildings.StoneMine;
import model.buildings.TownHall;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.disaster.AvalancheDisaster;
import model.disaster.SeaStormDisaster;
import model.disaster.TornadoDisaster;
import model.disaster.TsunamiDisaster;
import model.disaster.VolcanicEruptionDisaster;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.Road;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.units.Builder;
import model.units.Galley;
import model.units.Swordsman;
import model.units.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OptionalDisasterRegressionTest {
    @Test
    void tsunamiHitsExactlyThreeCoastHexesAndDestroysImprovements() {
        Fixture fixture = fixture(6, 6, TerrainType.COAST, 19L);
        Hex center = fixture.map().getHex(2, 2);
        Builder builder = new Builder(fixture.owner(), center);
        fixture.state().addUnit(builder);
        Farm farm = new Farm(fixture.owner());
        assertTrue(farm.placeOn(center));

        DisasterEvent event = new TsunamiDisaster().triggerAt(fixture.state(), 12, center);

        assertEquals(DisasterType.TSUNAMI, event.type());
        assertEquals(3, event.affectedPositions().size());
        assertTrue(event.affectedPositions().stream()
                .allMatch(position -> fixture.map().getHex(position.row(), position.column())
                        .getTerrainType() == TerrainType.COAST));
        assertEquals(70, builder.getHitPoints());
        assertNull(center.getBuilding());
    }

    @Test
    void volcanicEruptionUsesThreeHexLavaPathAndBlocksItForThreeTurns() {
        Fixture fixture = fixture(7, 7, TerrainType.SEA, 31L);
        Hex center = fixture.map().getHex(3, 1);
        center.setTerrainType(TerrainType.VOLCANO);
        for (int column = 2; column <= 4; column++) {
            fixture.map().getHex(3, column).setTerrainType(TerrainType.PLAINS);
        }
        Swordsman centerUnit = new Swordsman(fixture.owner(), center);
        Builder lavaUnit = new Builder(fixture.owner(), fixture.map().getHex(3, 2));
        Hex adjacentHex = fixture.map().getHex(2, 1);
        adjacentHex.setTerrainType(TerrainType.MOUNTAIN);
        Swordsman adjacentUnit = new Swordsman(fixture.owner(), adjacentHex);
        fixture.state().addUnit(centerUnit);
        fixture.state().addUnit(lavaUnit);
        fixture.state().addUnit(adjacentUnit);
        Farm farm = new Farm(fixture.owner());
        assertTrue(farm.placeOn(fixture.map().getHex(3, 2)));
        Road road = new Road(fixture.owner());
        assertTrue(road.placeOn(fixture.map().getHex(3, 2)));

        DisasterEvent event = new VolcanicEruptionDisaster()
                .triggerAt(fixture.state(), 14, center).orElseThrow();

        assertEquals(3, event.pathPositions().size());
        assertFalse(centerUnit.isAlive());
        assertEquals(40, lavaUnit.getHitPoints());
        assertEquals(70, adjacentUnit.getHitPoints());
        assertNull(fixture.map().getHex(3, 2).getBuilding());
        assertFalse(fixture.map().getHex(3, 2).hasRoad());
        for (MapPosition position : event.pathPositions()) {
            assertTrue(fixture.state().getClimateState().isTerrainBlocked(position, 17));
            assertFalse(fixture.state().getClimateState().isTerrainBlocked(position, 18));
        }
    }

    @Test
    void tornadoFollowsFourHexPathDamagesAndThrowsUnitsAndDestroysRoads() {
        Fixture fixture = fixture(7, 7, TerrainType.MOUNTAIN, 7L);
        for (int column = 1; column <= 4; column++) {
            fixture.map().getHex(3, column).setTerrainType(TerrainType.PLAINS);
        }
        fixture.map().getHex(2, 1).setTerrainType(TerrainType.GRASSLAND);
        Hex center = fixture.map().getHex(3, 1);
        Builder builder = new Builder(fixture.owner(), center);
        fixture.state().addUnit(builder);
        Road road = new Road(fixture.owner());
        assertTrue(road.placeOn(center));
        Farm farm = new Farm(fixture.owner());
        assertTrue(farm.placeOn(center));

        DisasterEvent event = new TornadoDisaster().triggerAt(fixture.state(), 16, center).orElseThrow();

        assertEquals(4, event.pathPositions().size());
        assertEquals(70, builder.getHitPoints());
        assertNotEquals(center, builder.getCurrentHex());
        assertFalse(center.hasRoad());
        assertEquals(60, farm.getHitPoints());
    }

    @Test
    void avalancheDamagesStructuresAndBlocksRouteUntilEndOfNextTurn() {
        Fixture fixture = fixture(7, 7, TerrainType.SEA, 13L);
        Hex center = fixture.map().getHex(3, 1);
        center.setTerrainType(TerrainType.MOUNTAIN);
        for (int column = 2; column <= 4; column++) {
            fixture.map().getHex(3, column).setTerrainType(TerrainType.PLAINS);
        }
        Builder builder = new Builder(fixture.owner(), fixture.map().getHex(3, 2));
        fixture.state().addUnit(builder);
        StoneMine mine = new StoneMine(fixture.owner());
        assertTrue(mine.placeOn(fixture.map().getHex(3, 2)));
        Road road = new Road(fixture.owner());
        assertTrue(road.placeOn(fixture.map().getHex(3, 2)));

        DisasterEvent event = new AvalancheDisaster().triggerAt(fixture.state(), 20, center).orElseThrow();

        assertEquals(4, event.pathPositions().size());
        assertEquals(60, builder.getHitPoints());
        assertEquals(50, mine.getHitPoints());
        assertFalse(fixture.map().getHex(3, 2).hasRoad());
        assertTrue(fixture.state().getClimateState().isTerrainBlocked(
                new MapPosition(3, 2), 21));
        assertFalse(fixture.state().getClimateState().isTerrainBlocked(
                new MapPosition(3, 2), 22));
    }

    @Test
    void seaStormDamagesShipsCoastalTargetsAndRemovesShipActionPoints() {
        Fixture fixture = fixture(7, 7, TerrainType.SEA, 23L);
        Hex center = fixture.map().getHex(2, 2);
        Hex coast = fixture.map().getHex(2, 3);
        coast.setTerrainType(TerrainType.COAST);
        Galley galley = new Galley(fixture.owner(), center);
        Swordsman swordsman = new Swordsman(fixture.owner(), coast);
        fixture.state().addUnit(galley);
        fixture.state().addUnit(swordsman);
        Dock dock = new Dock(fixture.owner());
        assertTrue(dock.placeOn(coast));
        int initialGalleyHealth = galley.getHitPoints();

        DisasterEvent event = new SeaStormDisaster().triggerAt(fixture.state(), 25, center);

        assertEquals(DisasterType.SEA_STORM, event.type());
        assertEquals(initialGalleyHealth - SeaStormDisaster.SHIP_DAMAGE, galley.getHitPoints());
        assertEquals(0, galley.getActionPoints());
        assertEquals(80, swordsman.getHitPoints());
        assertEquals(90, dock.getHitPoints());
    }

    @Test
    void blockedDisasterHexIsRejectedByMovementAndPathFinding() {
        Fixture fixture = fixture(6, 6, TerrainType.PLAINS, 41L);
        Hex origin = fixture.map().getHex(2, 2);
        Hex target = fixture.map().getHex(2, 3);
        origin.setDiscovered(true);
        target.setDiscovered(true);
        Builder builder = new Builder(fixture.owner(), origin);
        fixture.state().addUnit(builder);
        fixture.state().getClimateState().blockTerrain(List.of(new MapPosition(2, 3)),
                DisasterType.AVALANCHE, 2);

        var availability = new MovementController(fixture.state()).getMovementAvailability(builder, target);

        assertFalse(availability.available());
        assertTrue(availability.message().contains("blocked"));
    }

    @Test
    void disasterPathAndBlockageSurviveSerialization() throws Exception {
        Fixture fixture = fixture(6, 6, TerrainType.PLAINS, 47L);
        List<MapPosition> path = List.of(new MapPosition(2, 2), new MapPosition(2, 3));
        DisasterEvent event = new DisasterEvent(9, DisasterType.AVALANCHE, path.get(0), path, path, true);
        fixture.state().getClimateState().recordDisaster(event);
        fixture.state().getClimateState().blockTerrain(path, DisasterType.AVALANCHE, 11);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(fixture.state());
        }
        GameState restored;
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (GameState) input.readObject();
        }

        assertEquals(path, restored.getClimateState().getLatestDisaster().orElseThrow().pathPositions());
        assertTrue(restored.getClimateState().isTerrainBlocked(path.get(1), 11));
        assertFalse(restored.getClimateState().isTerrainBlocked(path.get(1), 12));
    }

    private static Fixture fixture(int width, int height, TerrainType terrain, long seed) {
        Hex[][] grid = new Hex[height][width];
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                grid[row][column] = new Hex(row, column, 0, terrain, null);
                grid[row][column].setDiscovered(true);
            }
        }
        GameMap map = new GameMap(grid);
        OwnerId owner = OwnerId.create();
        TownHall townHall = new TownHall(owner, 100, 10);
        assertTrue(townHall.placeOn(map.getHex(height - 1, width - 1)));
        List<Unit> units = new ArrayList<>();
        GameState state = new GameState(map, owner, new DeterministicRandom(seed), townHall, units);
        return new Fixture(owner, map, state);
    }

    private record Fixture(OwnerId owner, GameMap map, GameState state) {
    }
}
