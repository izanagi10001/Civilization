package controller;

import model.buildings.TownHall;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.units.Builder;
import model.units.Explorer;
import model.units.Unit;
import model.units.Worker;

import java.util.ArrayList;
import java.util.List;

import static model.generator.MapGenerator.MAP_HEIGHT;
import static model.generator.MapGenerator.MAP_WIDTH;

public class GameInitializer {

    private static final int INITIAL_FOOD = 50;
    private static final int INITIAL_WOOD = 50;
    private static final int INITIAL_STONE = 20;
    private static final int INITIAL_STORAGE_CAPACITY = 100;
    private static final int INITIAL_UNIT_CAP = 10;
    private static final int FOG_REVEAL_RADIUS = 3;

    public GameController setupNewGame() {
        GameMap gameMap = new GameMap();

        int centerRow = MAP_HEIGHT / 2;
        int centerCol = MAP_WIDTH / 2;
        Hex centerHex = gameMap.getHex(centerRow, centerCol);

        TownHall townHall = createTownHall(centerHex);
        grantInitialResources(townHall);

        List<Unit> startingUnits = spawnInitialUnits(centerHex);

        HexUtils.revealFogOfWar(centerHex, FOG_REVEAL_RADIUS, gameMap.getGrid());

        return new GameController(gameMap, townHall, startingUnits);
    }

    private TownHall createTownHall(Hex centerHex) {
        TownHall townHall = new TownHall(centerHex, INITIAL_STORAGE_CAPACITY, INITIAL_UNIT_CAP);
        centerHex.setBuilding(townHall);
        return townHall;
    }

    private void grantInitialResources(TownHall townHall) {
        townHall.getTreasury().addResource(ResourceType.FOOD, INITIAL_FOOD);
        townHall.getTreasury().addResource(ResourceType.WOOD, INITIAL_WOOD);
        townHall.getTreasury().addResource(ResourceType.STONE, INITIAL_STONE);
    }

    private List<Unit> spawnInitialUnits(Hex spawnHex) {
        List<Unit> units = new ArrayList<>();
        units.add(new Builder(spawnHex));
        units.add(new Builder(spawnHex));
        units.add(new Worker(spawnHex));
        units.add(new Worker(spawnHex));
        units.add(new Explorer(spawnHex));
        return units;
    }
}