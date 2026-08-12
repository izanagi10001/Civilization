package model.game;

import model.buildings.TownHall;
import model.map.GameMap;
import model.units.Unit;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Serializable aggregate root for every mutable piece of game state. */
public final class GameState implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final GameMap gameMap;
    private final TownHall playerTownHall;
    private final List<Unit> activeUnits;
    private int currentTurn;

    public GameState(GameMap gameMap, TownHall playerTownHall, List<Unit> activeUnits) {
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.playerTownHall = Objects.requireNonNull(playerTownHall, "playerTownHall");
        this.activeUnits = new ArrayList<>(Objects.requireNonNull(activeUnits, "activeUnits"));
        this.currentTurn = 1;
    }

    public GameMap getGameMap() {
        return gameMap;
    }

    public TownHall getPlayerTownHall() {
        return playerTownHall;
    }

    public List<Unit> getActiveUnits() {
        return Collections.unmodifiableList(activeUnits);
    }

    public int getCurrentTurn() {
        return currentTurn;
    }

    public boolean addUnit(Unit unit) {
        return unit != null && unit.isAlive() && !activeUnits.contains(unit) && activeUnits.add(unit);
    }

    public boolean removeUnit(Unit unit) {
        return activeUnits.remove(unit);
    }

    public void purgeDeadUnits() {
        activeUnits.removeIf(unit -> !unit.isAlive());
    }

    public void advanceTurn() {
        currentTurn++;
    }
}
