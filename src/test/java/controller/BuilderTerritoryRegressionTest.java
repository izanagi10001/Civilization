package controller;

import controller.unit.BuilderController;
import model.buildings.BuildingType;
import model.buildings.IronMine;
import model.buildings.LumberMill;
import model.buildings.StoneMine;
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
import org.junit.jupiter.api.Test;
import view.math.HexGeometry;
import view.math.TerritoryBorderGeometry;

import java.awt.Polygon;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuilderTerritoryRegressionTest {
    @Test
    void lumberMillBuildsOnOwnedForestContainingWood() {
        ConstructionFixture fixture = constructionFixture(TerrainType.FOREST, ResourceType.WOOD);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 5);
        BuilderController controller = new BuilderController(fixture.state());

        assertTrue(controller.getBuildAvailability(fixture.builder(), BuildingType.LUMBER_MILL).available());
        assertTrue(controller.constructBuilding(
                fixture.builder(),
                BuildingType.LUMBER_MILL,
                fixture.state().getPlayerTownHall().getTreasury(),
                fixture.state().getPlayerTownHall().getTechnologyManager(),
                fixture.state().getPlayerTownHall().getLevel(),
                1
        ));

        assertInstanceOf(LumberMill.class, fixture.target().getBuilding());
        assertEquals(0, fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.WOOD));
        assertEquals(0, fixture.state().getPlayerTownHall().getTreasury().getAmount(ResourceType.STONE));
    }

    @Test
    void stoneMineRequiresStoneMiningTechnology() {
        ConstructionFixture fixture = constructionFixture(TerrainType.MOUNTAIN, ResourceType.STONE);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 15);
        BuilderController controller = new BuilderController(fixture.state());

        var locked = controller.getBuildAvailability(fixture.builder(), BuildingType.STONE_MINE);

        assertFalse(locked.available());
        assertTrue(locked.message().contains("Stone Mining"));

        fixture.state().getPlayerTownHall().getTechnologyManager()
                .unlockTechnology(TechnologyType.STONE_MINE_TECH);

        assertTrue(controller.getBuildAvailability(fixture.builder(), BuildingType.STONE_MINE).available());
        assertTrue(controller.constructBuilding(
                fixture.builder(),
                BuildingType.STONE_MINE,
                fixture.state().getPlayerTownHall().getTreasury(),
                fixture.state().getPlayerTownHall().getTechnologyManager(),
                fixture.state().getPlayerTownHall().getLevel(),
                1
        ));
        assertInstanceOf(StoneMine.class, fixture.target().getBuilding());
    }

    @Test
    void stoneAndIronMinesCannotBeBuiltOnEachOthersResources() {
        ConstructionFixture fixture = constructionFixture(TerrainType.MOUNTAIN, ResourceType.IRON);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 35);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.STONE, 10);
        fixture.state().getPlayerTownHall().getTechnologyManager()
                .unlockTechnology(TechnologyType.STONE_MINE_TECH);
        fixture.state().getPlayerTownHall().getTechnologyManager()
                .unlockTechnology(TechnologyType.IRON_MINE_TECH);
        BuilderController controller = new BuilderController(fixture.state());

        var stoneMine = controller.getBuildAvailability(fixture.builder(), BuildingType.STONE_MINE);
        var ironMine = controller.getBuildAvailability(fixture.builder(), BuildingType.IRON_MINE);

        assertFalse(stoneMine.available());
        assertEquals(BuildingType.STONE_MINE.getPlacementRequirement(), stoneMine.message());
        assertTrue(ironMine.available());
        assertTrue(controller.constructBuilding(
                fixture.builder(),
                BuildingType.IRON_MINE,
                fixture.state().getPlayerTownHall().getTreasury(),
                fixture.state().getPlayerTownHall().getTechnologyManager(),
                fixture.state().getPlayerTownHall().getLevel(),
                1
        ));
        assertInstanceOf(IronMine.class, fixture.target().getBuilding());
    }

    @Test
    void resourceBuildingOutsidePlayerTerritoryIsRejectedWithReason() {
        ConstructionFixture fixture = constructionFixture(TerrainType.FOREST, ResourceType.WOOD);
        fixture.target().setInsideBorder(false);
        fixture.state().getPlayerTownHall().getTreasury().addResource(ResourceType.WOOD, 5);

        var availability = new BuilderController(fixture.state())
                .getBuildAvailability(fixture.builder(), BuildingType.LUMBER_MILL);

        assertFalse(availability.available());
        assertTrue(availability.message().contains("outside your territory"));
    }

    @Test
    void territoryGeometryDrawsOnlyTheOuterPerimeter() {
        Hex first = hex(0, 0, TerrainType.PLAINS, null);
        Hex second = hex(0, 1, TerrainType.PLAINS, null);
        first.setInsideBorder(true);
        second.setInsideBorder(true);
        GameMap map = new GameMap(new Hex[][]{{first, second}});
        Polygon[][] polygons = polygonsFor(map);
        TerritoryBorderGeometry geometry = new TerritoryBorderGeometry();

        assertEquals(10, geometry.calculate(map, polygons).size());

        second.setInsideBorder(false);

        assertEquals(6, geometry.calculate(map, polygons).size());
    }

    private ConstructionFixture constructionFixture(TerrainType terrainType, ResourceType resourceType) {
        OwnerId ownerId = OwnerId.create();
        Hex townHex = hex(0, 0, TerrainType.PLAINS, null);
        Hex target = hex(0, 1, terrainType, resourceType);
        townHex.setInsideBorder(true);
        target.setInsideBorder(true);
        GameMap map = new GameMap(new Hex[][]{{townHex, target}});
        TownHall townHall = new TownHall(ownerId, 100, 10);
        assertTrue(townHall.placeOn(townHex));
        Builder builder = new Builder(ownerId, target);
        GameState state = new GameState(
                map,
                ownerId,
                new DeterministicRandom(90L),
                townHall,
                List.of(builder)
        );
        return new ConstructionFixture(state, builder, target);
    }

    private Polygon[][] polygonsFor(GameMap map) {
        HexGeometry geometry = new HexGeometry(40);
        Polygon[][] polygons = new Polygon[map.getHeight()][map.getWidth()];
        for (Hex hex : map.getAllHexes()) {
            polygons[hex.getRow()][hex.getCol()] = geometry.getHexagonPolygon(hex.getCol(), hex.getRow());
        }
        return polygons;
    }

    private Hex hex(int row, int column, TerrainType terrainType, ResourceType resourceType) {
        return new Hex(row, column, 100, terrainType, resourceType);
    }

    private record ConstructionFixture(GameState state, Builder builder, Hex target) {
    }
}
