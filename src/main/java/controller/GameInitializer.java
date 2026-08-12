package controller;
import model.buildings.TownHall;
import model.game.GameState;
import model.map.GameMap;
import model.map.Hex;
import model.map.HexUtils;
import model.resources.ResourceType;
import model.units.*;
import java.util.ArrayList;
import java.util.List;

public class GameInitializer {
    public GameState setupNewGame() {
        GameMap gameMap = new GameMap();
        Hex centerHex = gameMap.getHex(gameMap.getHeight() / 2, gameMap.getWidth() / 2);
        TownHall townHall = new TownHall(100, 10);
        if (!townHall.placeOn(centerHex)) {
            throw new IllegalStateException("Could not place the town hall");
        }
        centerHex.setInsideBorder(true);
        townHall.getTreasury().addResource(ResourceType.FOOD, 50);
        townHall.getTreasury().addResource(ResourceType.WOOD, 50);
        townHall.getTreasury().addResource(ResourceType.STONE, 20);
        List<Unit> startingUnits = spawnInitialUnits(gameMap, centerHex);
        for (Hex h : HexUtils.getNeighbors(centerHex.getRow(), centerHex.getCol(), gameMap.getGrid())) h.setInsideBorder(true);
        HexUtils.revealFogOfWar(centerHex, 3, gameMap.getGrid());
        return new GameState(gameMap, townHall, startingUnits);
    }
    private List<Unit> spawnInitialUnits(GameMap gameMap, Hex centerHex) {
        List<Unit> units = new ArrayList<>();
        List<Hex> avHexes = HexUtils.getHexesInRadius(centerHex.getRow(), centerHex.getCol(), 1, gameMap.getGrid());
        avHexes.removeIf(hex -> hex == centerHex || hex.getTerrainType() == model.map.TerrainType.MOUNTAIN);
        Unit[] unitsToSpawn = { new Builder(null), new Builder(null), new Worker(null), new Worker(null), new Explorer(null) };
        int idx = 0;
        for (Unit u : unitsToSpawn) {
            if (idx < avHexes.size()) {
                Hex t = avHexes.get(idx);
                if (!u.placeAt(t)) continue;
                units.add(u);
                idx++;
            }
        }
        return units;
    }
}
