package controller.scenario;

import model.buildings.Bazaar;
import model.buildings.Farm;
import model.buildings.LumberMill;
import model.buildings.Monument;
import model.buildings.StoneMine;
import model.buildings.TownHall;
import model.buildings.TownHallLevel;
import model.buildings.TradingPost;
import model.climate.DisasterEvent;
import model.climate.DisasterType;
import model.climate.MapPosition;
import model.entity.OwnerId;
import model.game.GameState;
import model.happiness.HappinessStatus;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.map.Road;
import model.map.TerrainType;
import model.map.Wall;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.random.DeterministicRandom;
import model.resources.ResourceType;
import model.scenario.EvaluationScenario;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.factory.TribeUnitFactory;
import model.technology.TechnologyType;
import model.units.Archer;
import model.units.BorderExpander;
import model.units.Builder;
import model.units.Catapult;
import model.units.Explorer;
import model.units.Swordsman;
import model.units.Unit;
import model.units.Worker;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public final class EvaluationScenarioFactory {
    private static final int MAP_HEIGHT = 9;
    private static final int MAP_WIDTH = 12;
    private static final int TOWN_ROW = 4;
    private static final int TOWN_COLUMN = 4;

    private final Map<EvaluationScenario, Supplier<GameState>> registry;

    public EvaluationScenarioFactory() {
        registry = new EnumMap<>(EvaluationScenario.class);
        registry.put(EvaluationScenario.COMBAT_COMMAND, this::createCombatCommand);
        registry.put(EvaluationScenario.DIPLOMATIC_CROSSROADS, this::createDiplomaticCrossroads);
        registry.put(EvaluationScenario.RESILIENT_EMPIRE, this::createResilientEmpire);
    }

    public GameState create(EvaluationScenario scenario) {
        Supplier<GameState> factory = registry.get(Objects.requireNonNull(scenario, "scenario"));
        if (factory == null) throw new IllegalArgumentException("Unsupported evaluation scenario: " + scenario);
        return factory.get();
    }

    private GameState createCombatCommand() {
        ScenarioContext context = createContext(10_010L, 1);
        upgradeTownHall(context.townHall(), TownHallLevel.SETTLEMENT);
        upgradeTownHall(context.townHall(), TownHallLevel.CAPITAL);
        Hex attackerHex = context.map().getHex(4, 5);
        Hex defenderHex = context.map().getHex(4, 6);
        Tribe warrior = tribe(context, "Iron Guard", TribeType.WARRIOR, 4, 7);
        warrior.declareWar();

        addUnit(context, new Swordsman(context.playerId(), attackerHex));
        addUnit(context, new Archer(context.playerId(), attackerHex));
        addUnit(context, new Catapult(context.playerId(), context.map().getHex(5, 5)));
        addUnit(context, new Swordsman(warrior.getOwnerId(), defenderHex));
        addUnit(context, new Archer(warrior.getOwnerId(), defenderHex));
        Wall wall = new Wall(warrior.getOwnerId());
        if (!wall.placeOn(context.map().getEdge(attackerHex, defenderHex).orElseThrow(), defenderHex)) {
            throw new IllegalStateException("Could not place the combat scenario wall");
        }

        GameState state = build(context);
        publishScenario(state, EvaluationScenario.COMBAT_COMMAND);
        state.getNotificationCenter().publish(new GameNotification(1, NotificationType.WAR_DECLARED,
                "The Iron Guard frontline is hostile and protected by a Wall."));
        return state;
    }

    private GameState createDiplomaticCrossroads() {
        ScenarioContext context = createContext(20_020L, 2);
        upgradeTownHall(context.townHall(), TownHallLevel.SETTLEMENT);
        Tribe farmer = tribe(context, "Greenfield Kin", TribeType.FARMER, 3, 8);
        Tribe trader = tribe(context, "Amber Caravan", TribeType.TRADER, 1, 7);
        Tribe warrior = tribe(context, "Red Spear", TribeType.WARRIOR, 7, 7);
        Tribe mountain = tribe(context, "Granite Circle", TribeType.MOUNTAIN, 6, 9);
        Tribe coastal = tribe(context, "Tide Council", TribeType.COASTAL, 4, 10);

        farmer.changeRelation(20);
        offerMission(farmer, 1);
        trader.changeRelation(70);
        if (!trader.formAlliance()) throw new IllegalStateException("Could not form the scenario alliance");
        offerMission(trader, 1);
        warrior.declareWar();
        mountain.changeRelation(-20);

        for (Tribe tribe : context.tribes()) {
            addUnit(context, TribeUnitFactory.createGuardian(tribe, tribe.getCampHex(), 1));
        }
        addUnit(context, new Explorer(context.playerId(), context.map().getHex(4, 5)));
        addUnit(context, new Builder(context.playerId(), context.map().getHex(5, 4)));

        Bazaar bazaar = new Bazaar(context.playerId());
        if (!bazaar.placeOn(context.map().getHex(3, 4))) {
            throw new IllegalStateException("Could not place the diplomacy scenario Bazaar");
        }
        Hex postHex = context.map().getHex(4, 6);
        postHex.setInsideBorder(true);
        TradingPost tradingPost = new TradingPost(OwnerId.create());
        if (!tradingPost.placeOn(postHex)) {
            throw new IllegalStateException("Could not place the diplomacy scenario Trading Post");
        }

        GameState state = build(context);
        publishScenario(state, EvaluationScenario.DIPLOMATIC_CROSSROADS);
        state.getNotificationCenter().publish(new GameNotification(1, NotificationType.MISSION_AVAILABLE,
                "Greenfield Kin offers a resource-delivery mission."));
        state.getNotificationCenter().publish(new GameNotification(1, NotificationType.ALLIANCE_FORMED,
                "Amber Caravan begins as an allied trade partner."));
        return state;
    }

    private GameState createResilientEmpire() {
        ScenarioContext context = createContext(30_030L, 3);
        upgradeTownHall(context.townHall(), TownHallLevel.SETTLEMENT);
        context.townHall().getTechnologyManager().unlockTechnology(TechnologyType.STONE_MINE_TECH);
        Hex farmHex = context.map().getHex(3, 4);
        Hex lumberHex = context.map().getHex(5, 3);
        Hex mineHex = context.map().getHex(5, 5);
        Hex monumentHex = context.map().getHex(4, 5);
        placeBuilding(new Farm(context.playerId()), farmHex);
        placeBuilding(new LumberMill(context.playerId()), lumberHex);
        placeBuilding(new StoneMine(context.playerId()), mineHex);
        placeBuilding(new Monument(context.playerId()), monumentHex);

        Worker farmWorker = new Worker(context.playerId(), farmHex);
        Worker lumberWorker = new Worker(context.playerId(), lumberHex);
        Worker mineWorker = new Worker(context.playerId(), mineHex);
        stationWorker(farmHex, farmWorker);
        stationWorker(lumberHex, lumberWorker);
        stationWorker(mineHex, mineWorker);
        addUnit(context, farmWorker);
        addUnit(context, lumberWorker);
        addUnit(context, mineWorker);
        addUnit(context, new Builder(context.playerId(), context.map().getHex(3, 5)));
        addUnit(context, new BorderExpander(context.playerId(), context.map().getHex(4, 6)));

        List<Hex> roadHexes = List.of(
                context.map().getHex(4, 4),
                context.map().getHex(4, 5),
                context.map().getHex(4, 6)
        );
        for (Hex hex : roadHexes) {
            if (!new Road(context.playerId()).placeOn(hex)) {
                throw new IllegalStateException("Could not place a scenario Road");
            }
        }
        Wall wall = new Wall(context.playerId());
        Hex wallOrigin = context.map().getHex(4, 5);
        Hex wallNeighbor = context.map().getHex(4, 6);
        if (!wall.placeOn(context.map().getEdge(wallOrigin, wallNeighbor).orElseThrow(), wallOrigin)) {
            throw new IllegalStateException("Could not place the resilience scenario Wall");
        }

        GameState state = build(context);
        state.getHappiness().adjustInstantly(3);
        if (!state.getClimateState().beginTurnProcessing(10)
                || !state.getClimateState().canRollDisaster(10)
                || !state.getClimateState().advanceSeasonAfter(10)) {
            throw new IllegalStateException("Could not prepare the scenario climate state");
        }
        for (int turn = 1; turn <= 10; turn++) state.advanceTurn();
        List<MapPosition> flooded = List.of(new MapPosition(3, 4), new MapPosition(4, 4),
                new MapPosition(4, 5));
        state.getClimateState().recordDisaster(new DisasterEvent(
                10, DisasterType.FLOOD, new MapPosition(4, 4), flooded, true));
        publishScenario(state, EvaluationScenario.RESILIENT_EMPIRE);
        state.getNotificationCenter().publish(new GameNotification(10, NotificationType.SEASON_CHANGED,
                "Summer began after the tenth Turn."));
        state.getNotificationCenter().publish(new GameNotification(10, NotificationType.NATURAL_DISASTER,
                "A visible flood affected the central settlement."));
        if (state.getHappiness().getStatus() != HappinessStatus.GOLDEN_AGE) {
            throw new IllegalStateException("The resilience scenario must begin in a Golden Age");
        }
        return state;
    }

    private ScenarioContext createContext(long seed, int territoryRadius) {
        GameMap map = createMap();
        OwnerId playerId = OwnerId.parse(String.format("00000000-0000-0000-0000-%012d", seed));
        TownHall townHall = new TownHall(playerId, 500, 20);
        Hex townHex = map.getHex(TOWN_ROW, TOWN_COLUMN);
        if (!townHall.placeOn(townHex)) throw new IllegalStateException("Could not place scenario Town Hall");
        for (Hex hex : HexUtils.getHexesInRadius(TOWN_ROW, TOWN_COLUMN, territoryRadius, map.getGrid())) {
            hex.setInsideBorder(true);
        }
        addTreasuryResources(townHall);
        return new ScenarioContext(map, playerId, townHall, new DeterministicRandom(seed),
                new ArrayList<>(), new ArrayList<>());
    }

    private GameMap createMap() {
        Hex[][] grid = new Hex[MAP_HEIGHT][MAP_WIDTH];
        for (int row = 0; row < MAP_HEIGHT; row++) {
            for (int column = 0; column < MAP_WIDTH; column++) {
                TerrainType terrain = terrainAt(row, column);
                ResourceType resource = resourceAt(row, column, terrain);
                double capacity = resource == null ? 0 : 500;
                grid[row][column] = new Hex(row, column, capacity, terrain, resource);
                grid[row][column].setDiscovered(true);
            }
        }
        return new GameMap(grid);
    }

    private TerrainType terrainAt(int row, int column) {
        if (column == MAP_WIDTH - 1) return TerrainType.SEA;
        if (column == MAP_WIDTH - 2) return TerrainType.COAST;
        if (row == 0 && column >= 8 || row == 8 && column >= 8) return TerrainType.MOUNTAIN_RANGE;
        if (row == 2 && column == 6 || row == 5 && column == 5
                || row == 6 && column == 6 || row == 6 && column == 9) {
            return TerrainType.MOUNTAIN;
        }
        if (row == 2 && column == 3 || row == 5 && column == 3 || row == 6 && column == 2) {
            return TerrainType.FOREST;
        }
        if (row == 3 && column == 4 || row == 3 && column == 5 || row == 5 && column == 4) {
            return TerrainType.GRASSLAND;
        }
        return TerrainType.PLAINS;
    }

    private ResourceType resourceAt(int row, int column, TerrainType terrain) {
        if (terrain == TerrainType.FOREST) return ResourceType.WOOD;
        if (terrain == TerrainType.MOUNTAIN) {
            return row == 6 && column == 6 ? ResourceType.IRON : ResourceType.STONE;
        }
        if (terrain == TerrainType.GRASSLAND) return ResourceType.FOOD;
        if (terrain == TerrainType.COAST && row % 2 == 0) return ResourceType.FOOD;
        return null;
    }

    private Tribe tribe(ScenarioContext context, String name, TribeType type, int row, int column) {
        Tribe tribe = new Tribe(name, type, context.map().getHex(row, column));
        tribe.discover();
        context.tribes().add(tribe);
        return tribe;
    }

    private void addUnit(ScenarioContext context, Unit unit) {
        if (unit == null || unit.getCurrentHex() == null || !unit.getCurrentHex().containsUnit(unit)) {
            throw new IllegalStateException("Could not place a scenario unit");
        }
        context.units().add(unit);
    }

    private void placeBuilding(model.buildings.Building building, Hex hex) {
        if (!building.placeOn(hex)) throw new IllegalStateException("Could not place a scenario building");
    }

    private void stationWorker(Hex hex, Worker worker) {
        if (hex.getBuilding() == null || !hex.getBuilding().stationWorker(worker, 1)) {
            throw new IllegalStateException("Could not station a scenario Worker");
        }
    }

    private void upgradeTownHall(TownHall townHall, TownHallLevel targetLevel) {
        if (!townHall.upgradeTo(targetLevel)) {
            throw new IllegalStateException("Could not prepare the scenario Town Hall");
        }
    }

    private void offerMission(Tribe tribe, int turn) {
        if (!tribe.offerMission(turn)) throw new IllegalStateException("Could not offer a scenario mission");
    }

    private GameState build(ScenarioContext context) {
        return new GameState(context.map(), context.playerId(), context.randomSource(), context.townHall(),
                context.units(), context.tribes());
    }

    private void addTreasuryResources(TownHall townHall) {
        townHall.getTreasury().addResource(ResourceType.FOOD, 180);
        townHall.getTreasury().addResource(ResourceType.WOOD, 180);
        townHall.getTreasury().addResource(ResourceType.STONE, 180);
        townHall.getTreasury().addResource(ResourceType.IRON, 180);
    }

    private void publishScenario(GameState state, EvaluationScenario scenario) {
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.EVALUATION_SCENARIO,
                scenario.getDisplayName() + " is ready. Open Events to review its presentation goals."));
    }

    private record ScenarioContext(GameMap map, OwnerId playerId, TownHall townHall,
                                   DeterministicRandom randomSource, List<Unit> units, List<Tribe> tribes) {
    }
}
