package controller;

import controller.movement.MovementController;
import controller.production.NavalProductionController;
import controller.turn.TurnContext;
import controller.turn.system.FishingBoatHarvestSystem;
import controller.turn.system.NavalProductionSystem;
import model.combat.CombatResolver;
import model.combat.damage.MilitaryDamageChain;
import model.buildings.Dock;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.entity.OwnerId;
import model.game.GameState;
import model.generator.PirateGenerator;
import model.generator.MapGenerationSettings;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.TerrainType;
import model.naval.PirateBehaviorService;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.units.FishingBoat;
import model.units.Galley;
import model.units.Pirate;
import model.units.UnitType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.GameSaveManager;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NavalRegressionTest {
    @Test
    void navalUnitsMoveOnlyAcrossSeaWithoutSailingResearch() {
        GameState state = navalFixture();
        Hex firstSea = state.getGameMap().getHex(1, 1);
        Hex secondSea = state.getGameMap().getHex(1, 2);
        Hex coast = state.getGameMap().getHex(1, 0);
        Galley galley = new Galley(state.getPlayerId(), firstSea);
        assertTrue(state.addUnit(galley));
        MovementController movement = new MovementController(state);

        assertTrue(movement.moveUnit(galley, secondSea));
        assertFalse(movement.getMovementAvailability(galley, coast).available());
        assertEquals(2, galley.getActionPoints());
    }

    @Test
    void eachDockRunsAnIndependentNavalQueueAndLaunchesIntoSea() {
        GameState state = navalFixture();
        Dock dock = assertInstanceOf(Dock.class, state.getGameMap().getHex(1, 0).getBuilding());
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 100);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.IRON, 20);
        NavalProductionController controller = new NavalProductionController(state);

        assertTrue(controller.queue(dock, UnitType.FISHING_BOAT));
        assertFalse(controller.getAvailability(dock, UnitType.GALLEY).available());
        new NavalProductionSystem().onTurnEvent(new TurnContext(state, 1));
        assertEquals(1, dock.getActiveProductionOrder().getTurnsRemaining());
        new NavalProductionSystem().onTurnEvent(new TurnContext(state, 2));

        FishingBoat boat = state.getPlayerUnits().stream()
                .filter(FishingBoat.class::isInstance)
                .map(FishingBoat.class::cast)
                .findFirst().orElseThrow();
        assertEquals(TerrainType.SEA, boat.getCurrentHex().getTerrainType());
        assertSame(boat, boat.getCurrentHex().getFirstUnit().orElseThrow());
        assertTrue(controller.getAvailability(dock, UnitType.GALLEY).available());
    }

    @Test
    void fishingBoatHarvestsRemoteFishIntoTheSharedTreasury() {
        GameState state = navalFixture();
        Hex fish = state.getGameMap().getHex(1, 2);
        fish.setResourceType(ResourceType.FOOD);
        fish.setResourceCapacity(5);
        FishingBoat boat = new FishingBoat(state.getPlayerId(), fish);
        assertTrue(state.addUnit(boat));
        TurnContext context = new TurnContext(state, 1);

        new FishingBoatHarvestSystem().onTurnEvent(context);
        new FishingBoatHarvestSystem().onTurnEvent(context);
        context.resources().settle();

        assertEquals(3, state.getPlayerTownHall().getTreasury().getAmount(ResourceType.FOOD));
        assertEquals(2, fish.getResourceCapacity());
        assertEquals(3, boat.getLastTurnYield());
    }

    @Test
    void generatedPiratesStayAtSeaAndAwayFromTheOpening() {
        GameState state = new GameInitializer(new MapGenerationSettings(40, 32)).setupNewGame(9_121L);
        Hex townHex = state.getPlayerTownHall().getCurrentHex();
        List<Pirate> pirates = state.getActiveUnits().stream()
                .filter(Pirate.class::isInstance).map(Pirate.class::cast).toList();

        assertFalse(pirates.isEmpty());
        for (Pirate pirate : pirates) {
            assertEquals(TerrainType.SEA, pirate.getCurrentHex().getTerrainType());
            assertTrue(HexUtils.distance(state.getGameMap(), townHex, pirate.getCurrentHex()) >= 9);
        }
    }

    @Test
    void piratePrioritizesAndDamagesAnAdjacentFishingBoat() {
        GameState state = navalFixtureWithoutDock();
        Hex pirateHex = state.getGameMap().getHex(0, 1);
        Hex targetHex = state.getGameMap().getHex(0, 2);
        Pirate pirate = new Pirate(OwnerId.create(), pirateHex);
        FishingBoat boat = new FishingBoat(state.getPlayerId(), targetHex);
        assertTrue(state.addUnit(pirate));
        assertTrue(state.addUnit(boat));

        new PirateBehaviorService().process(state, 1);

        assertEquals(70, boat.getHitPoints());
        assertEquals(1, pirate.getActionPoints());
        assertTrue(state.getNotificationCenter().getNotifications().stream()
                .anyMatch(notification -> notification.type() == model.notification.NotificationType.PIRATE_ATTACK));
    }

    @Test
    void galleyAndPirateResolveCombatThroughTheSharedDicePipeline() {
        GameState state = navalFixtureWithoutDock();
        Galley galley = new Galley(state.getPlayerId(), state.getGameMap().getHex(0, 1));
        Pirate pirate = new Pirate(OwnerId.create(), state.getGameMap().getHex(0, 2));
        assertTrue(state.addUnit(galley));
        assertTrue(state.addUnit(pirate));
        int[] rolls = {6, 1};
        AtomicInteger index = new AtomicInteger();
        CombatResolver combat = new CombatResolver(state, () -> rolls[index.getAndIncrement()],
                new MilitaryDamageChain());

        var result = combat.attackUnits(galley.getCurrentHex(), pirate.getCurrentHex());

        assertTrue(result.successful());
        assertFalse(pirate.isAlive());
        assertFalse(state.getActiveUnits().contains(pirate));
        assertEquals(2, galley.getActionPoints());
        assertEquals(1, result.defenderHitsTaken());
    }

    @Test
    void savePreservesDockOrderAndNavalHexLinks(@TempDir Path directory) {
        GameState state = navalFixture();
        Dock dock = assertInstanceOf(Dock.class, state.getGameMap().getHex(1, 0).getBuilding());
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 100);
        state.getPlayerTownHall().getTreasury().addResource(ResourceType.IRON, 20);
        assertTrue(new NavalProductionController(state).queue(dock, UnitType.GALLEY));
        GameSaveManager saves = new GameSaveManager(directory.resolve("naval.dat"));

        assertTrue(saves.save(state));
        GameState loaded = saves.load().orElseThrow();
        Dock loadedDock = assertInstanceOf(Dock.class, loaded.getGameMap().getHex(1, 0).getBuilding());

        assertNotNull(loadedDock.getActiveProductionOrder());
        assertEquals(UnitType.GALLEY, loadedDock.getActiveProductionOrder().getUnitType());
        assertSame(loadedDock, loadedDock.getCurrentHex().getBuilding());
    }

    private static GameState navalFixture() {
        GameState state = navalFixtureWithoutDock();
        TownHall townHall = state.getPlayerTownHall();
        assertTrue(townHall.upgradeTo(TownHallLevel.SETTLEMENT));
        Dock dock = new Dock(state.getPlayerId());
        assertTrue(dock.placeOn(state.getGameMap().getHex(1, 0)));
        return state;
    }

    private static GameState navalFixtureWithoutDock() {
        OwnerId owner = OwnerId.create();
        Hex[][] grid = new Hex[2][4];
        for (int row = 0; row < grid.length; row++) {
            for (int column = 0; column < grid[row].length; column++) {
                TerrainType terrain = column == 0 ? TerrainType.COAST : TerrainType.SEA;
                grid[row][column] = new Hex(row, column, 500, terrain, null);
                grid[row][column].setDiscovered(true);
                grid[row][column].setInsideBorder(true);
            }
        }
        grid[0][0].setTerrainType(TerrainType.PLAINS);
        GameMap map = new GameMap(grid);
        TownHall townHall = new TownHall(owner, 1_000, 20);
        assertTrue(townHall.placeOn(grid[0][0]));
        return new GameState(map, owner, new DeterministicRandom(91L), townHall, new ArrayList<>());
    }
}
