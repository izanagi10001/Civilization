package controller.opening;

import controller.GameInitializer;
import controller.TurnController;
import controller.infrastructure.InfrastructureController;
import controller.movement.MovementController;
import controller.production.ProductionController;
import controller.unit.BuilderController;
import controller.unit.WorkerController;
import model.buildings.BuildingType;
import model.buildings.IronMine;
import model.buildings.TownHall;
import model.entity.OwnerId;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.TerrainType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.technology.TechnologyType;
import model.units.Builder;
import model.units.Unit;
import model.units.UnitDomain;
import model.units.UnitType;
import model.units.Worker;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TerrainConstructionRegressionTest {
    @Test
    void loadedCivilianBudgetsAreCappedWithoutRefillingSpentApOrChangingHealthAndCharges() throws Exception {
        for (UnitType type : List.of(UnitType.BUILDER, UnitType.WORKER, UnitType.BORDER_EXPANDER, UnitType.EXPLORER)) {
            for (int remaining : List.of(0, 1, 6)) {
                Unit original = type.create(OwnerId.create(), null);
                if (original instanceof Builder builder) builder.build(1);
                original.applyDamage(23);
                var maximum = Unit.class.getDeclaredField("maxActionPoints");
                maximum.setAccessible(true);
                maximum.setInt(original, 8);
                var current = Unit.class.getDeclaredField("actionPoints");
                current.setAccessible(true);
                current.setInt(original, remaining);
                Unit loaded = roundTrip(original);
                int limit = type == UnitType.EXPLORER ? 5 : 4;
                assertEquals(limit, loaded.getMaxActionPoints());
                assertEquals(Math.min(limit, remaining), loaded.getActionPoints());
                assertEquals(original.getId(), loaded.getId());
                assertEquals(original.getOwnerId(), loaded.getOwnerId());
                assertEquals(77, loaded.getHitPoints());
                if (loaded instanceof Builder builder) assertEquals(2, builder.getCharges());
                loaded.resetActionPoints();
                assertEquals(limit, loaded.getActionPoints());
            }
        }
    }

    @Test
    void everyLandUnitCanEnterMineableMountainsButNotRanges() {
        for (UnitType type : UnitType.values()) {
            if (type.create(OwnerId.create(), null).getDomain() != UnitDomain.LAND) continue;
            GameState state = rowFixture(TerrainType.MOUNTAIN, ResourceType.IRON, 2);
            Unit unit = type.create(state.getPlayerId(), state.getGameMap().getHex(0, 0));
            assertTrue(state.addUnit(unit));
            MovementController movement = new MovementController(state);
            Hex target = state.getGameMap().getHex(0, 1);
            assertTrue(movement.moveUnit(unit, target), type.name());
            assertEquals(unit.getMaxActionPoints() - 2, unit.getActionPoints());
            Hex range = state.getGameMap().getHex(0, 0);
            range.setTerrainType(TerrainType.MOUNTAIN_RANGE);
            unit.resetActionPoints();
            assertFalse(movement.getMovementAvailability(unit, range).available());
        }
    }

    @Test
    void starvationStillAllowsOneDryForestOrMineableMountainStep() {
        for (TerrainType terrain : List.of(TerrainType.FOREST, TerrainType.MOUNTAIN)) {
            GameState state = rowFixture(terrain, ResourceType.NONE, 2);
            Builder builder = new Builder(state.getPlayerId(), state.getGameMap().getHex(0, 0));
            assertTrue(state.addUnit(builder));
            builder.applyStarvationPenalty();
            assertTrue(new MovementController(state).moveUnit(builder, state.getGameMap().getHex(0, 1)));
            assertEquals(0, builder.getActionPoints());
            assertEquals(3, builder.getCharges());
        }
    }

    @Test
    void threeSuccessfulBuildingsUseExactlyThreeLifetimeChargesAndImmediatelyRemoveBuilder() {
        GameState state = rowFixture(TerrainType.FOREST, ResourceType.WOOD, 4);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 15);
        Builder builder = new Builder(state.getPlayerId(), state.getGameMap().getHex(0, 1));
        assertTrue(state.addUnit(builder));
        BuilderController construction = new BuilderController(state);
        for (int column = 1; column <= 3; column++) {
            Hex target = state.getGameMap().getHex(0, column);
            builder.resetActionPoints();
            if (builder.getCurrentHex() != target) assertTrue(new MovementController(state).moveUnit(builder, target));
            int beforeAp = builder.getActionPoints();
            assertTrue(construction.constructBuilding(builder, BuildingType.LUMBER_MILL,
                    state.getPlayerTownHall().getTreasury(), state.getPlayerTownHall().getTechnologyManager(), 1));
            assertEquals(beforeAp - 1, builder.getActionPoints());
            assertEquals(3 - column, builder.getCharges());
            assertNotNull(target.getBuilding());
            if (column < 3) assertTrue(builder.isAlive());
        }
        assertFalse(builder.isAlive());
        assertNull(builder.getCurrentHex());
        assertFalse(state.getActiveUnits().contains(builder));
        assertTrue(state.getGameMap().getAllHexes().stream().noneMatch(hex -> hex.containsUnit(builder)));
        assertEquals(0, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
        assertThrows(IllegalStateException.class, () -> builder.build(1));
        assertEquals(0, builder.getCharges());
    }

    @Test
    void roadAndWallConstructionAlsoRemoveBuilderOnItsThirdCharge() {
        for (boolean wallLast : List.of(false, true)) {
            GameState state = rowFixture(TerrainType.PLAINS, ResourceType.NONE, 2);
            state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 15);
            state.getPlayerTownHall().getTreasury().addResource(ResourceType.STONE, 19);
            Hex first = state.getGameMap().getHex(0, 1);
            Hex second = state.getGameMap().getHex(0, 0);
            Builder builder = new Builder(state.getPlayerId(), first);
            assertTrue(state.addUnit(builder));
            InfrastructureController infrastructure = new InfrastructureController(state);
            assertTrue(infrastructure.buildRoad(builder));
            if (!wallLast) assertTrue(infrastructure.buildWall(builder, second));
            assertTrue(new MovementController(state).moveUnit(builder, second));
            assertTrue(infrastructure.buildRoad(builder));
            if (wallLast) assertTrue(infrastructure.buildWall(builder, first));
            assertEquals(0, builder.getCharges());
            assertFalse(builder.isAlive());
            assertFalse(state.getActiveUnits().contains(builder));
            assertNull(builder.getCurrentHex());
        }
    }

    @Test
    void failedConstructionCannotSpendApChargesOrResources() {
        GameState state = rowFixture(TerrainType.FOREST, ResourceType.WOOD, 2);
        Builder builder = new Builder(state.getPlayerId(), state.getGameMap().getHex(0, 1));
        BuilderController construction = new BuilderController(state);
        assertFalse(construction.constructBuilding(builder, BuildingType.LUMBER_MILL,
                state.getPlayerTownHall().getTreasury(), state.getPlayerTownHall().getTechnologyManager(), 1));
        assertEquals(4, builder.getActionPoints());
        assertEquals(3, builder.getCharges());
        assertNull(builder.getCurrentHex().getBuilding());
        assertThrows(IllegalStateException.class, () -> builder.build(0));
        assertThrows(IllegalStateException.class, () -> builder.build(5));
        assertEquals(3, builder.getCharges());
        builder.resetActionPoints();
        assertEquals(3, builder.getCharges());
    }

    @Test
    void generatedIronSiteCanBeResearchedBuiltAndStaffedWithAFundedTreasury() {
        GameState state = new GameInitializer().setupNewGame(8101L);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 50);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.STONE, 30);
        Hex iron = state.getGameMap().getAllHexes().stream().filter(Hex::isInsideBorder)
                .filter(BuildingType.IRON_MINE::isPlacementValid).findFirst().orElseThrow();
        assertTrue(iron.isDiscovered());
        Builder builder = state.getPlayerUnits().stream().filter(Builder.class::isInstance)
                .map(Builder.class::cast).findFirst().orElseThrow();
        Worker worker = state.getPlayerUnits().stream().filter(Worker.class::isInstance)
                .map(Worker.class::cast).findFirst().orElseThrow();
        moveViaTown(state, builder, iron);
        BuilderController construction = new BuilderController(state);
        assertFalse(construction.getBuildAvailability(builder, BuildingType.IRON_MINE).available());
        ProductionController production = new ProductionController(state);
        assertFalse(production.queueTechnology(TechnologyType.IRON_MINE_TECH));
        for (TechnologyType technology : List.of(TechnologyType.STONE_MINE_TECH, TechnologyType.IRON_MINE_TECH)) {
            assertTrue(production.queueTechnology(technology));
            for (int turn = 0; turn < technology.getRequiredTurns(); turn++) new TurnController(state).endTurn();
            assertTrue(state.getPlayerTownHall().getTechnologyManager().isUnlocked(technology));
        }
        var available = construction.getBuildAvailability(builder, BuildingType.IRON_MINE);
        assertTrue(available.available(), available.message());
        assertTrue(construction.constructBuilding(builder, BuildingType.IRON_MINE,
                state.getPlayerTownHall().getTreasury(), state.getPlayerTownHall().getTechnologyManager(), 1));
        assertInstanceOf(IronMine.class, iron.getBuilding());
        moveViaTown(state, worker, iron);
        if (worker.getActionPoints() == 0) new TurnController(state).endTurn();
        assertTrue(new WorkerController().stationWorker(worker, 1));
        int before = state.getPlayerTownHall().getTreasury().getAmount(ResourceType.IRON);
        double capacity = iron.getResourceCapacity();
        new TurnController(state).endTurn();
        assertTrue(state.getPlayerTownHall().getTreasury().getAmount(ResourceType.IRON) > before);
        assertTrue(iron.getResourceCapacity() < capacity);
    }

    private void moveViaTown(GameState state, Unit unit, Hex target) {
        MovementController movement = new MovementController(state);
        Hex town = state.getPlayerTownHall().getCurrentHex();
        for (Hex step : List.of(town, target)) {
            if (unit.getCurrentHex() == step) continue;
            if (!movement.getMovementAvailability(unit, step).available()) new TurnController(state).endTurn();
            assertTrue(movement.moveUnit(unit, step), movement.getMovementAvailability(unit, step).message());
        }
    }

    private GameState rowFixture(TerrainType terrain, ResourceType resource, int length) {
        OwnerId owner = OwnerId.create();
        Hex[] row = new Hex[length];
        for (int column = 0; column < length; column++) {
            row[column] = new Hex(0, column, 500, column == 0 ? TerrainType.PLAINS : terrain, resource);
            row[column].setDiscovered(true);
            row[column].setInsideBorder(true);
        }
        TownHall town = new TownHall(owner, 100, 10);
        assertTrue(town.placeOn(row[0]));
        return new GameState(new GameMap(new Hex[][]{row}), owner, new DeterministicRandom(7), town, List.of());
    }

    private Unit roundTrip(Unit original) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(original);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (Unit) input.readObject();
        }
    }
}
