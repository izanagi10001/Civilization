package model.entity;

import model.buildings.Building;
import model.buildings.TownHall;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexEdge;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.random.DeterministicRandom;
import model.save.SaveSlot;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.units.Builder;
import model.units.Unit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;
import util.save.GameStateValidator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityIdentityRegressionTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void everyExistingMajorEntityHasAUniqueIdentifierAndCreationTime() {
        Instant beforeCreation = Instant.now().minusSeconds(1);
        Fixture fixture = fixture();
        Instant afterCreation = Instant.now().plusSeconds(1);
        List<Identifiable> entities = identifiedEntities(fixture.state());

        Set<EntityId> identifiers = entities.stream().map(Identifiable::getId).collect(Collectors.toSet());
        assertEquals(entities.size(), identifiers.size());
        for (Identifiable entity : entities) {
            assertNotNull(entity.getId());
            assertNotNull(entity.getCreatedAt());
            assertNotEquals(EntityTime.LEGACY_CREATION_TIME, entity.getCreatedAt());
            assertFalse(entity.getCreatedAt().isBefore(beforeCreation));
            assertFalse(entity.getCreatedAt().isAfter(afterCreation));
        }
    }

    @Test
    void offlineSaveAndLoadPreserveEveryIdentifierAndCreationTime() {
        Fixture fixture = fixture();
        Map<EntityId, Instant> beforeSave = identitySnapshot(fixture.state());
        GameSaveManager saves = GameSaveManager.forDirectory(temporaryDirectory.resolve("offline-saves"));

        assertTrue(saves.save(SaveSlot.MANUAL_ONE, fixture.state()).successful());
        GameState loaded = saves.load(SaveSlot.MANUAL_ONE).getGameState().orElseThrow();

        assertEquals(beforeSave, identitySnapshot(loaded));
        assertEquals(fixture.state().getId(), loaded.getId());
        assertEquals(fixture.state().getCreatedAt(), loaded.getCreatedAt());
    }

    @Test
    void legacyEntitiesReceiveStableFallbackTimesWithoutChangingTheirIdentifiers() throws Exception {
        Fixture fixture = fixture();
        EntityId expectedLegacyGameId = new EntityId(fixture.state().getPlayerId().value());
        clearField(fixture.state(), GameState.class, "id");
        for (Identifiable entity : identifiedEntities(fixture.state())) {
            clearCreatedAt(entity);
        }

        GameState firstLoad = roundTrip(fixture.state());
        GameState secondLoad = roundTrip(fixture.state());

        assertEquals(expectedLegacyGameId, firstLoad.getId());
        assertEquals(expectedLegacyGameId, secondLoad.getId());
        assertTrue(identitySnapshot(firstLoad).values().stream()
                .allMatch(EntityTime.LEGACY_CREATION_TIME::equals));
        assertEquals(identitySnapshot(firstLoad), identitySnapshot(secondLoad));
        new GameStateValidator().requireValid(firstLoad);
    }

    @Test
    void defaultOfflineSaveDirectoryRemainsBackwardCompatible() {
        Path expected = Path.of(System.getProperty("user.home"), ".civilization6", "saves")
                .toAbsolutePath().normalize();

        assertEquals(expected, GameSaveManager.defaultSaveDirectory().toAbsolutePath().normalize());
    }

    private static Fixture fixture() {
        Hex[][] grid = new Hex[2][3];
        for (int row = 0; row < grid.length; row++) {
            for (int column = 0; column < grid[row].length; column++) {
                grid[row][column] = new Hex(row, column, 10, TerrainType.PLAINS, null);
                grid[row][column].setDiscovered(true);
                grid[row][column].setInsideBorder(true);
            }
        }
        GameMap map = new GameMap(grid);
        OwnerId playerId = OwnerId.create();
        TownHall townHall = new TownHall(playerId, 100, 10);
        assertTrue(townHall.placeOn(grid[0][0]));
        Builder builder = new Builder(playerId, grid[0][1]);
        Road road = new Road(playerId);
        assertTrue(road.placeOn(grid[1][0]));
        HexEdge defendedEdge = map.getEdge(grid[0][0], grid[1][0]).orElseThrow();
        Wall wall = new Wall(playerId);
        assertTrue(wall.placeOn(defendedEdge, grid[0][0]));
        Tribe tribe = new Tribe("Identity Keepers", TribeType.FARMER, grid[1][2]);
        tribe.changeRelation(20);
        assertTrue(tribe.offerMission(1));
        GameState state = new GameState(map, playerId, new DeterministicRandom(91L),
                townHall, List.of(builder), List.of(tribe));
        return new Fixture(state);
    }

    private static List<Identifiable> identifiedEntities(GameState state) {
        List<Identifiable> entities = new ArrayList<>();
        entities.add(state);
        entities.addAll(state.getActiveUnits());
        for (Tribe tribe : state.getTribes()) {
            entities.add(tribe);
            entities.add(tribe.getCamp());
            tribe.getMission().ifPresent(entities::add);
        }
        for (Hex hex : state.getGameMap().getAllHexes()) {
            if (hex == null) continue;
            Building building = hex.getBuilding();
            if (building != null && entities.stream().noneMatch(existing -> existing == building)) {
                entities.add(building);
            }
            hex.getRoad().ifPresent(road -> {
                if (entities.stream().noneMatch(existing -> existing == road)) entities.add(road);
            });
        }
        for (HexEdge edge : state.getGameMap().getEdges()) {
            edge.getWall().ifPresent(wall -> {
                if (entities.stream().noneMatch(existing -> existing == wall)) entities.add(wall);
            });
        }
        return List.copyOf(entities);
    }

    private static Map<EntityId, Instant> identitySnapshot(GameState state) {
        Map<EntityId, Instant> snapshot = new LinkedHashMap<>();
        identifiedEntities(state).forEach(entity -> snapshot.put(entity.getId(), entity.getCreatedAt()));
        return Map.copyOf(snapshot);
    }

    private static void clearCreatedAt(Identifiable entity) throws ReflectiveOperationException {
        Class<?> type;
        if (entity instanceof GameState) type = GameState.class;
        else if (entity instanceof Unit) type = Unit.class;
        else if (entity instanceof Building) type = Building.class;
        else if (entity instanceof Road) type = Road.class;
        else if (entity instanceof Wall) type = Wall.class;
        else if (entity instanceof Tribe) type = Tribe.class;
        else type = entity.getClass();
        clearField(entity, type, "createdAt");
    }

    private static void clearField(Object target, Class<?> declaringType, String name)
            throws ReflectiveOperationException {
        Field field = declaringType.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T roundTrip(T value) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(value);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (T) input.readObject();
        }
    }

    private record Fixture(GameState state) {
    }
}
