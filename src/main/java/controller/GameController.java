package controller;

import model.buildings.TownHall;
import model.map.GameMap;
import model.units.Unit;
import java.util.List;

public class GameController {

    private final GameMap gameMap;
    private final TownHall playerTownHall;
    private final List<Unit> activeUnits;
    private int currentTurn;

    public GameController(GameMap gameMap, TownHall playerTownHall, List<Unit> activeUnits) {
        this.gameMap = gameMap;
        this.playerTownHall = playerTownHall;
        this.activeUnits = activeUnits;
        this.currentTurn = 1;
    }

    public GameMap getGameMap() { return gameMap; }

    public TownHall getPlayerTownHall() { return playerTownHall; }

    public List<Unit> getActiveUnits() { return activeUnits; }

    public int getCurrentTurn() { return currentTurn; }

    public void incrementTurn() {
        this.currentTurn++;
    }

    public void purgeDeadUnits() {
        activeUnits.removeIf(unit -> !unit.isAlive());
    }
}