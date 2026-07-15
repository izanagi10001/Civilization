package controller;

import model.buildings.TownHall;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.units.*;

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

        TownHall townHall = new TownHall(centerHex, INITIAL_STORAGE_CAPACITY, INITIAL_UNIT_CAP);
        centerHex.setBuilding(townHall);

        townHall.getTreasury().addResource(ResourceType.FOOD, INITIAL_FOOD);
        townHall.getTreasury().addResource(ResourceType.WOOD, INITIAL_WOOD);
        townHall.getTreasury().addResource(ResourceType.STONE, INITIAL_STONE);

        List<Unit> startingUnits = spawnInitialUnits(gameMap, centerHex);

        HexUtils.revealFogOfWar(centerHex, FOG_REVEAL_RADIUS, gameMap.getGrid());

        return new GameController(gameMap, townHall, startingUnits);
    }

    private List<Unit> spawnInitialUnits(GameMap gameMap, Hex centerHex) {
        List<Unit> units = new ArrayList<>();
        List<Hex> availableHexes = HexUtils.getHexesInRadius(centerHex.getRow(), centerHex.getCol(), 1, gameMap.getGrid());
        availableHexes.removeIf(hex -> hex.getTerrainType() != null && hex.getTerrainType().name().equals("MOUNTAIN"));

        Unit[] unitsToSpawn = {
                new Builder(centerHex),
                new Builder(centerHex),
                new Worker(centerHex),
                new Worker(centerHex),
                new Explorer(centerHex)
        };

        int hexIndex = 0;
        for (Unit u : unitsToSpawn) {
            Hex targetHex = centerHex;

            if (hexIndex < availableHexes.size()) {
                targetHex = availableHexes.get(hexIndex);
                hexIndex++;
            }

            u.setHex(targetHex);
            targetHex.setUnit(u);
            units.add(u);
        }
        return units;
    }
}